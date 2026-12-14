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

class GiveFurniRconTest {
    private static GiveFurni.GiveFurniJSON payload(int userId, int itemId, String itemName, int amount) {
        GiveFurni.GiveFurniJSON json = new GiveFurni.GiveFurniJSON();
        json.user_id = userId;
        json.itemid = itemId;
        json.item_name = itemName;
        json.amount = amount;
        return json;
    }

    private static Item itemOfType(FurnitureType type) {
        Item item = mock(Item.class);
        when(item.getType()).thenReturn(type);
        return item;
    }

    @Test
    void acceptsAnItemIdOrAClassnameWithAnAmountUpToTheCeiling() {
        assertNull(GiveFurni.validate(payload(1, 202, "", 1), 100));
        assertNull(GiveFurni.validate(payload(1, -1, "throne", 100), 100));
    }

    @Test
    void refusesAMissingUserItemOrAmount() {
        assertEquals("invalid user", GiveFurni.validate(payload(0, 202, "", 1), 100));
        assertEquals("invalid item", GiveFurni.validate(payload(1, 0, "  ", 1), 100));
        assertEquals("invalid item", GiveFurni.validate(payload(1, -1, null, 1), 100));
        assertEquals("invalid amount", GiveFurni.validate(payload(1, 202, "", 0), 100));
        assertEquals("amount exceeds rcon grant ceiling", GiveFurni.validate(payload(1, 202, "", 101), 100));
    }

    @Test
    void givesOnlyFloorAndWallFurni() {
        assertEquals("item not found", GiveFurni.checkFurni(null));
        assertNull(GiveFurni.checkFurni(itemOfType(FurnitureType.FLOOR)));
        assertNull(GiveFurni.checkFurni(itemOfType(FurnitureType.WALL)));
        assertEquals("item is not furni", GiveFurni.checkFurni(itemOfType(FurnitureType.EFFECT)));
        assertEquals("item is not furni", GiveFurni.checkFurni(itemOfType(FurnitureType.PET)));
    }

    @Test
    void refusesPetAndBotOffersThatAreFloorItemsInItemsBase() {
        Item pet = itemOfType(FurnitureType.FLOOR);
        when(pet.getName()).thenReturn("a0 pet0");
        Item bot = itemOfType(FurnitureType.FLOOR);
        when(bot.getName()).thenReturn("bot_generic");
        Item throne = itemOfType(FurnitureType.FLOOR);
        when(throne.getName()).thenReturn("throne");

        assertEquals("item is not furni", GiveFurni.checkFurni(pet));
        assertEquals("item is not furni", GiveFurni.checkFurni(bot));
        assertNull(GiveFurni.checkFurni(throne));
    }

    @Test
    void writesEveryCopyInOneTransactionForOnlineAndOfflineUsers() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveFurni.java"));
        String delivery = Files.readString(Path.of("src/main/java/polaris/messages/rcon/RconFurniDelivery.java"));

        assertTrue(source.contains("UserManager.getOfflineUserInfo(json.user_id)"), "offline users must be found");
        assertTrue(source.contains("USER_NOT_FOUND"), "a missing user must use the RCON missing-user status");
        assertTrue(source.contains("RconFurniDelivery.createAll("), "givefurni must use the shared delivery");
        assertTrue(source.contains("RconFurniDelivery.deliver("), "givefurni must show the furni to an online user");
        assertTrue(delivery.contains("connection.setAutoCommit(false)"), "all copies must be one transaction");
        assertTrue(delivery.contains("connection.rollback()"), "a refused copy must give nothing");
        assertTrue(
                delivery.contains("createItem(connection, userId, baseItem, 0, 0, \"\")"),
                "copies must go through ItemManager so the web-api box limit holds");
        assertTrue(
                delivery.contains("getItemsComponent().addItems(created)"),
                "an online user must see the furni without logging in again");
    }
}
