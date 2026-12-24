package polaris.hotel.catalog;

import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionGuildFurni;
import polaris.hotel.items.interactions.InteractionGuildGate;

/**
 * What a gift box can hold: one single furni that may be given. The catalog tells clients so with the offer, and the
 * gift purchase checks the same rule again.
 */
public final class CatalogGiftRules {
    private CatalogGiftRules() {}

    /** Whether the offer can be sent as a gift at all, whoever sends it. */
    static boolean offeredAsGift(CatalogItem item) {
        if (item.getHabbiconId() > 0 || item.isRentOffer() || !isSingle(item)) return false;

        for (Item baseItem : item.getBaseItems()) {
            if (baseItem == null || !baseItem.allowGift() || !fitsGift(item, baseItem)) return false;
        }

        return true;
    }

    /** Whether the offer is one furni, not a pack or a set. */
    public static boolean isSingle(CatalogItem item) {
        return item.getAmount() <= 1 && item.getBaseItems().size() == 1;
    }

    /** Whether a box can hold this part of the offer: no badge, bot, pet, effect or group furni, and only one of it. */
    public static boolean fitsGift(CatalogItem item, Item baseItem) {
        if (baseItem == null
                || item.getItemAmount(baseItem.getId()) > 1
                || baseItem.getType() == FurnitureType.BADGE
                || Item.isBot(baseItem)
                || Item.isPet(baseItem)
                || baseItem.getName().contains("avatar_effect")) {
            return false;
        }

        Class<?> interaction = baseItem.getInteractionType() == null
                ? null
                : baseItem.getInteractionType().getType();
        return interaction != InteractionGuildFurni.class && interaction != InteractionGuildGate.class;
    }
}
