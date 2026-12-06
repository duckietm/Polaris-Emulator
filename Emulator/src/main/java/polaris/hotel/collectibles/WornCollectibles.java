package polaris.hotel.collectibles;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntFunction;
import polaris.hotel.collectibles.CollectibleData.Owned;
import polaris.hotel.collectibles.CollectibleData.Product;
import polaris.hotel.collectibles.CollectibleData.WornOutfit;
import polaris.hotel.items.Item;

/**
 * What a user wears that is a collectible, for the user infostand: the avatar collectible put on in the avatar
 * editor, and each owned clothing collectible one of whose figure sets is in the user's look. Each comes with the
 * serial of the user's copy (the lowest when they own several) and the size of its series (the product's mint
 * limit, 0 when unlimited).
 */
public final class WornCollectibles {
    /** At most this many entries go out: a look has a handful of parts. */
    public static final int MAX_ENTRIES = 16;

    private WornCollectibles() {}

    /** One worn collectible. {@code avatar} marks the avatar collectible. */
    public record Worn(Product product, int serial, int seriesSize, boolean avatar) {}

    /** The figure set ids of a look such as {@code hd-180-1.ch-210-66}. */
    public static Set<Integer> figureSetIds(String look) {
        Set<Integer> ids = new HashSet<>();
        if (look == null || look.isBlank()) return ids;

        for (String part : look.split("\\.")) {
            String[] fields = part.split("-");
            if (fields.length < 2) continue;
            try {
                ids.add(Integer.parseInt(fields[1]));
            } catch (NumberFormatException ignored) {
                // A broken part names no set.
            }
        }
        return ids;
    }

    /**
     * The worn collectibles: the avatar collectible first, then the clothing in product code order.
     *
     * @param owned the user's tokens
     * @param products every product by code
     * @param outfit the avatar collectible the user wears, if any
     * @param look the user's current look
     * @param baseItems furni types, for a clothing product whose figure sets come from its furni
     */
    public static List<Worn> list(
            List<Owned> owned,
            Map<String, Product> products,
            Optional<WornOutfit> outfit,
            String look,
            IntFunction<Item> baseItems) {
        List<Worn> worn = new ArrayList<>();
        if (owned == null || products == null) return worn;

        long avatarAsset = outfit == null ? -1 : outfit.map(WornOutfit::assetId).orElse(-1L);
        Map<String, Owned> lowestByProduct = new LinkedHashMap<>();
        String avatarProduct = null;

        for (Owned token : owned) {
            if (token == null) continue;
            if (token.assetId() == avatarAsset) {
                Product product = products.get(token.productCode());
                if (product != null) {
                    worn.add(new Worn(product, token.serial(), seriesSize(product), true));
                    avatarProduct = product.productCode();
                }
            }
            lowestByProduct.merge(token.productCode(), token, (a, b) -> b.serial() < a.serial() ? b : a);
        }

        Set<Integer> lookSets = figureSetIds(look);
        List<Worn> clothing = new ArrayList<>();
        for (Owned token : lowestByProduct.values()) {
            Product product = products.get(token.productCode());
            if (product == null
                    || product.productType() != CollectibleData.TYPE_CLOTHING
                    || product.productCode().equals(avatarProduct)) continue;

            boolean inLook = CollectibleFurniTypes.wireFigureSetIds(product, baseItems).stream()
                    .anyMatch(lookSets::contains);
            if (inLook) clothing.add(new Worn(product, token.serial(), seriesSize(product), false));
        }
        clothing.sort(Comparator.comparing(entry -> entry.product().productCode()));
        worn.addAll(clothing);

        return worn.size() > MAX_ENTRIES ? List.copyOf(worn.subList(0, MAX_ENTRIES)) : worn;
    }

    private static int seriesSize(Product product) {
        return Math.max(0, product.mintLimit());
    }
}
