package polaris.hotel.catalog;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Set;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemInteraction;
import polaris.hotel.items.interactions.InteractionDefault;
import polaris.hotel.items.interactions.InteractionGuildFurni;

/** The gift button was offered for packs, badges, bots, pets and effects, which the gift purchase then refused. */
class CatalogGiftRulesTest {
    private static Item furni(FurnitureType type, String name, Class<? extends polaris.hotel.users.UserItem> kind) {
        Item furni = mock(Item.class);
        when(furni.getType()).thenReturn(type);
        when(furni.getName()).thenReturn(name);
        when(furni.allowGift()).thenReturn(true);
        when(furni.getInteractionType()).thenReturn(new ItemInteraction(name, kind));
        return furni;
    }

    private static CatalogItem offer(int amount, Item... items) {
        CatalogItem offer = mock(CatalogItem.class);
        when(offer.getAmount()).thenReturn(amount);
        when(offer.getBaseItems()).thenReturn(Set.of(items));
        when(offer.getItemAmount(anyInt())).thenReturn(1);
        return offer;
    }

    @Test
    void oneFurniIsAGift() {
        Item chair = furni(FurnitureType.FLOOR, "chair_a", InteractionDefault.class);
        assertTrue(CatalogGiftRules.offeredAsGift(offer(1, chair)));

        when(chair.allowGift()).thenReturn(false);
        assertFalse(CatalogGiftRules.offeredAsGift(offer(1, chair)));
    }

    @Test
    void packsAndSetsAreNot() {
        Item chair = furni(FurnitureType.FLOOR, "chair_a", InteractionDefault.class);
        Item table = furni(FurnitureType.FLOOR, "table_a", InteractionDefault.class);
        assertFalse(CatalogGiftRules.offeredAsGift(offer(5, chair)));
        assertFalse(CatalogGiftRules.offeredAsGift(offer(1, chair, table)));
        assertFalse(CatalogGiftRules.offeredAsGift(offer(1)));
    }

    @Test
    void neitherAreBadgesEffectsAndGroupFurni() {
        assertFalse(
                CatalogGiftRules.offeredAsGift(offer(1, furni(FurnitureType.BADGE, "ABC", InteractionDefault.class))));
        assertFalse(CatalogGiftRules.offeredAsGift(
                offer(1, furni(FurnitureType.EFFECT, "avatar_effect1", InteractionDefault.class))));
        assertFalse(CatalogGiftRules.offeredAsGift(
                offer(1, furni(FurnitureType.FLOOR, "gld_chair", InteractionGuildFurni.class))));
    }

    @Test
    void rentedOffersAreNot() {
        CatalogItem rent = offer(1, furni(FurnitureType.FLOOR, "chair_a", InteractionDefault.class));
        when(rent.isRentOffer()).thenReturn(true);
        assertFalse(CatalogGiftRules.offeredAsGift(rent));
    }
}
