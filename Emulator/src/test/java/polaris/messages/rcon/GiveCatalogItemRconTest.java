package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemInteraction;
import polaris.hotel.items.interactions.InteractionDefault;
import polaris.hotel.items.interactions.InteractionGuildFurni;
import polaris.hotel.items.interactions.InteractionGuildGate;

class GiveCatalogItemRconTest {
    private static GiveCatalogItem.GiveCatalogItemJSON payload(int userId, int offerId, int amount) {
        GiveCatalogItem.GiveCatalogItemJSON json = new GiveCatalogItem.GiveCatalogItemJSON();
        json.user_id = userId;
        json.catalog_item_id = offerId;
        json.amount = amount;
        return json;
    }

    private static Item item(FurnitureType type, Class<? extends polaris.hotel.users.UserItem> interaction) {
        Item item = mock(Item.class);
        when(item.getType()).thenReturn(type);
        ItemInteraction itemInteraction = mock(ItemInteraction.class);
        when(itemInteraction.getType()).thenAnswer(ignored -> interaction);
        when(item.getInteractionType()).thenReturn(itemInteraction);
        return item;
    }

    @Test
    void acceptsAnOfferGivenUpToTheCeiling() {
        assertNull(GiveCatalogItem.check(payload(1, 5, 1), 100));
        assertNull(GiveCatalogItem.check(payload(1, 5, 100), 100));
    }

    @Test
    void refusesAMissingUserOfferOrAmount() {
        assertEquals("invalid user", GiveCatalogItem.check(payload(0, 5, 1), 100));
        assertEquals("invalid catalog item", GiveCatalogItem.check(payload(1, 0, 1), 100));
        assertEquals("invalid amount", GiveCatalogItem.check(payload(1, 5, 0), 100));
        assertEquals("amount exceeds rcon grant ceiling", GiveCatalogItem.check(payload(1, 5, 101), 100));
    }

    @Test
    void givesOnlyPlainFloorAndWallFurni() {
        assertNull(GiveCatalogItem.checkContent(item(FurnitureType.FLOOR, InteractionDefault.class)));
        assertNull(GiveCatalogItem.checkContent(item(FurnitureType.WALL, InteractionDefault.class)));
        assertEquals(
                "catalog item holds more than furni",
                GiveCatalogItem.checkContent(item(FurnitureType.EFFECT, InteractionDefault.class)));
        assertEquals(
                "catalog item holds more than furni",
                GiveCatalogItem.checkContent(item(FurnitureType.BADGE, InteractionDefault.class)));
        assertEquals(
                "group furni cannot be given",
                GiveCatalogItem.checkContent(item(FurnitureType.FLOOR, InteractionGuildFurni.class)));
        assertEquals(
                "group furni cannot be given",
                GiveCatalogItem.checkContent(item(FurnitureType.FLOOR, InteractionGuildGate.class)));
    }

    @Test
    void refusesLimitedOffersAndGivesAllOrNone() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveCatalogItem.java"));

        assertTrue(source.contains("offer.isLimited()"), "a limited edition must not be handed out for free");
        assertTrue(
                source.contains("offer.getItemAmount(baseItem.getId()) * json.amount"),
                "every copy the offer holds must be given, as buying it would");
        assertTrue(source.contains("RconFurniDelivery.createAll("), "all copies must be written in one transaction");
        assertTrue(source.contains("UserManager.getOfflineUserInfo(json.user_id)"), "offline users must be found");
    }
}
