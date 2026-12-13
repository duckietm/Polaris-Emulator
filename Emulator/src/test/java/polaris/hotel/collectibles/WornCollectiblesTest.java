package polaris.hotel.collectibles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import polaris.hotel.collectibles.CollectibleData.Owned;
import polaris.hotel.collectibles.CollectibleData.Product;
import polaris.hotel.collectibles.CollectibleData.WornOutfit;
import polaris.hotel.collectibles.WornCollectibles.Worn;

class WornCollectiblesTest {
    private static Product product(String code, int type, List<Integer> sets, int mintLimit) {
        return new Product(code, type, "1", 0, "rare", "", sets, null, 0, false, mintLimit, 0);
    }

    private static final Product HAT = product("hat", CollectibleData.TYPE_CLOTHING, List.of(3001), 100);
    private static final Product SHIRT = product("shirt", CollectibleData.TYPE_CLOTHING, List.of(4001), -1);
    private static final Product LOOK = product("look", CollectibleData.TYPE_CLOTHING, List.of(), 50);
    private static final Product SOFA = product("sofa", CollectibleData.TYPE_FLOOR, List.of(), 10);
    private static final Map<String, Product> PRODUCTS = Map.of("hat", HAT, "shirt", SHIRT, "look", LOOK, "sofa", SOFA);

    @Test
    void readsTheFigureSetsOfALook() {
        assertEquals(Set.of(180, 210, 3001), WornCollectibles.figureSetIds("hd-180-1.ch-210-66.ha-3001-62-1"));
        assertTrue(WornCollectibles.figureSetIds("").isEmpty());
        assertEquals(Set.of(180), WornCollectibles.figureSetIds("hd-180-1.broken.ch-x-1"));
    }

    @Test
    void listsTheAvatarCollectibleFirstThenTheClothingInTheLookWithTheLowestSerial() {
        List<Owned> owned = List.of(
                new Owned(1, 7, "hat", 12),
                new Owned(2, 7, "hat", 4),
                new Owned(3, 7, "shirt", 9),
                new Owned(4, 7, "look", 2),
                new Owned(5, 7, "sofa", 1));

        List<Worn> worn = WornCollectibles.list(
                owned,
                PRODUCTS,
                Optional.of(new WornOutfit(4, "hd-1", "M")),
                "hd-180-1.ha-3001-62.ch-210-66",
                id -> null);

        assertEquals(2, worn.size());
        assertEquals(new Worn(LOOK, 2, 50, true), worn.getFirst());
        assertEquals(new Worn(HAT, 4, 100, false), worn.get(1));
    }

    @Test
    void anUnlimitedSeriesHasNoSizeAndNothingIsWornWithoutTokens() {
        List<Worn> worn = WornCollectibles.list(
                List.of(new Owned(3, 7, "shirt", 9)), PRODUCTS, Optional.empty(), "ch-4001-1", id -> null);

        assertEquals(List.of(new Worn(SHIRT, 9, 0, false)), worn);
        assertTrue(WornCollectibles.list(List.of(), PRODUCTS, Optional.empty(), "ch-4001-1", id -> null)
                .isEmpty());
    }
}
