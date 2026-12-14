package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.GiftCurrency;
import polaris.hotel.items.interactions.InteractionGift;

class SendGiftContractTest {
    private static String source() throws Exception {
        return Files.readString(Path.of("src/main/java/polaris/messages/rcon/SendGift.java"));
    }

    @Test
    void validatesGiftTargetsAndItemsBeforeCreatingInventoryRows() throws Exception {
        String source = source();

        assertTrue(source.contains("json.user_id <= 0"), "RCON gifts must reject invalid target users");
        assertTrue(source.contains("json.itemid <= 0"), "RCON gifts must reject invalid item ids");
        assertTrue(source.contains("baseItem.allowGift()"), "RCON gifts must respect the item giftability flag");
        assertTrue(
                source.contains("UserManager.getOfflineUserInfo(json.user_id)"),
                "RCON gifts must resolve offline users through UserManager");
        assertTrue(
                source.contains("USER_NOT_FOUND"),
                "RCON gifts must report missing users with the RCON missing-user status");
    }

    @Test
    void sanitizesGiftMessageAndHandlesMissingGiftConfiguration() throws Exception {
        String source = source();

        assertTrue(
                source.contains("sanitizeGiftMessage(json.message)"),
                "RCON gift extraData must use a sanitized message");
        assertTrue(
                source.contains("replace('\\t', ' ').replace('\\r', ' ').replace('\\n', ' ')"),
                "RCON gift messages must not inject gift extraData delimiters");
        assertTrue(
                source.contains("hotel.gifts.length.max"),
                "RCON gift messages must respect the configured gift length limit");
        assertTrue(
                source.contains("giftFurnis.size()"),
                "RCON gift creation must guard against empty gift wrapper configuration");
        assertTrue(
                source.contains("RconFurniDelivery.createGift("),
                "RCON gifts must create the wrapper for the target user");
    }

    @Test
    void writesContentAndWrapperInOneTransaction() throws Exception {
        String source = source();
        String delivery = Files.readString(Path.of("src/main/java/polaris/messages/rcon/RconFurniDelivery.java"));
        int method = delivery.indexOf("static UserItem createGift(");
        int autoCommit = delivery.indexOf("connection.setAutoCommit(false);", method);
        int content =
                delivery.indexOf("itemManager.createGiftContent(connection, userId, content, 0, 0, \"\")", method);
        int wrapper = delivery.indexOf("itemManager.createItem(connection, userId, wrapper, 0, 0,", method);
        int commit = delivery.indexOf("connection.commit();", wrapper);

        assertTrue(method > 0 && autoCommit > method && content > autoCommit && wrapper > content && commit > wrapper);
        assertTrue(delivery.indexOf("connection.rollback();", method) > method, "a refused row must leave nothing");
        assertFalse(source.contains("createGift(userInfo.getUsername()"), "no separate, uncommitted wrapper write");
        assertTrue(source.contains("\"failed to create gift\""), "a database error keeps its system-error answer");
        assertTrue(source.contains("\"gift could not be given\""), "a refused row is a refusal, not a system error");
        assertFalse(source.contains("e.getMessage()"), "database errors must not reach the caller");
    }

    @Test
    void anOnlineUserWithoutAConnectionDoesNotTurnADeliveredGiftIntoAFailure() throws Exception {
        String source = source();

        assertFalse(source.contains("user.getClient().sendResponse"), "the client may be null");
        assertTrue(
                source.contains("RconFurniDelivery.deliver(environment, userInfo.getId(), List.of(gift))"),
                "the user is looked up again after the write and the client is null-checked");
    }

    @Test
    void theGiftDataNamesTheContentOrTheCurrency() {
        assertEquals(
                "1\t42\t0\t0\t0\thi\t0\t0\t"
                        + InteractionGift.trustedSenderField(true).substring(1),
                SendGift.giftData(null, 42, "hi"));
        GiftCurrency credits = new GiftCurrency(GiftCurrency.CREDITS, 500);
        assertEquals(credits.giftData("hi"), SendGift.giftData(credits, 0, "hi"));
    }
}
