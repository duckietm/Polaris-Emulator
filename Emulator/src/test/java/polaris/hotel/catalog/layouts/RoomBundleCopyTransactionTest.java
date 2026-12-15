package polaris.hotel.catalog.layouts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * A room bundle was copied statement by statement with every error only logged, so the buyer kept paying for a room
 * that was missing or empty, and a room that did not load threw after the copy and refunded a room that existed.
 */
class RoomBundleCopyTransactionTest {

    private static String source() throws Exception {
        return Files.readString(Path.of("src/main/java/polaris/hotel/catalog/layouts/RoomBundleLayout.java"));
    }

    @Test
    void theCopyIsOneTransactionThatSaysWhetherItExists() throws Exception {
        String layout = source();
        int method = layout.indexOf("public RoomBundleGrant giveRoom(User user, int userId, String userName) {");
        int give = layout.indexOf("roomId = copyRoomTo(this.room, userId, userName);", method);
        assertTrue(method > 0 && give > method);
        assertTrue(layout.indexOf("return RoomBundleGrant.FAILED;", give) > give);

        int shared = layout.indexOf("public static int copyRoomTo(Room source, int userId, String userName)");
        int autoCommit = layout.indexOf("connection.setAutoCommit(false);", shared);
        int copy = layout.indexOf("int roomId = copyRoom(connection, source, userId, userName);", autoCommit);
        int commit = layout.indexOf("connection.commit();", copy);

        assertTrue(shared > 0 && autoCommit > shared && copy > autoCommit && commit > copy);
        assertTrue(layout.indexOf("connection.rollback();", copy) > copy);
        assertTrue(layout.contains("return this.giveRoom(user, userId, userName) == RoomBundleGrant.GIVEN;"));
    }

    @Test
    void aRoomThatDoesNotLoadIsStillDelivered() throws Exception {
        String layout = source();
        int load = layout.indexOf("Room r = Emulator.getGameEnvironment().getRoomManager().loadRoom(roomId);");

        assertTrue(load > 0);
        assertTrue(layout.indexOf("if (r != null) {", load) > load);
    }

    @Test
    void theOldEntryPointsStayForPluginsAndRcon() throws Exception {
        String layout = source();

        assertTrue(layout.contains("public void buyRoom(User user) {"));
        assertTrue(layout.contains("public void buyRoom(User user, int userId, String userName) {"));
    }

    private static int count(String text, String part) {
        int count = 0;
        for (int at = text.indexOf(part); at >= 0; at = text.indexOf(part, at + 1)) {
            count++;
        }
        return count;
    }

    @Test
    void anOnlineUserWithoutAConnectionAndABundleWithoutARoomDoNotThrow() throws Exception {
        String layout = source();
        int method = layout.indexOf("public RoomBundleGrant giveRoom(User user, int userId, String userName) {");
        String body = layout.substring(method, layout.indexOf("public static int copyRoomTo(", method));

        // Both sends used to throw on a null client; the second one after the copy was committed.
        assertEquals(2, count(body, "user.getClient().sendResponse"));
        assertEquals(2, count(body, "user.getClient() != null"));
        // loadItems(null) dereferenced the missing room.
        assertTrue(body.indexOf("if (source == null) return RoomBundleGrant.NO_ROOM;")
                < body.indexOf("this.loadItems(source);"));
        assertTrue(body.contains("if (source == null) return RoomBundleGrant.NO_ROOM;"));
    }
}
