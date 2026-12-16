package polaris.messages.incoming.modtool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.math3.util.Pair;
import org.junit.jupiter.api.Test;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;

/** ":anew", ":uc" and ":uc hotel" sent packets the server had no handler for: the classification window never opened. */
class UserClassificationTest {

    private static final int NOW = 1_800_000_000;

    private static User user(int id, String name, String permission, int accountCreated) {
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);

        when(user.getUserInfo()).thenReturn(info);
        when(info.getId()).thenReturn(id);
        when(info.getUsername()).thenReturn(name);
        when(info.getAccountCreated()).thenReturn(accountCreated);
        if (permission != null) when(user.hasPermission(permission)).thenReturn(true);

        return user;
    }

    private static final List<User> ROOM = List.of(
            user(1, "Mod", Permission.ACC_SUPPORTTOOL, NOW - 999_999),
            user(2, "Amb", Permission.ACC_AMBASSADOR, NOW - 999_999),
            user(3, "Fresh", null, NOW - 3600),
            user(4, "Old", null, NOW - UserClassification.NEW_ACCOUNT_SECONDS - 1));

    @Test
    void namesTheClassOfEveryone() {
        List<Pair<Integer, Pair<String, String>>> all = UserClassification.classify(ROOM, "", NOW);

        assertEquals(4, all.size());
        assertEquals("staff", all.get(0).getValue().getValue());
        assertEquals("ambassador", all.get(1).getValue().getValue());
        assertEquals("new", all.get(2).getValue().getValue());
        assertEquals("regular", all.get(3).getValue().getValue());
        assertEquals(UserClassification.classify(ROOM, "all", NOW).size(), 4);
    }

    @Test
    void anewListsOnlyNewAccounts() {
        List<Pair<Integer, Pair<String, String>>> fresh = UserClassification.classify(ROOM, " NEW ", NOW);

        assertEquals(1, fresh.size());
        assertEquals(3, fresh.get(0).getKey());
        assertEquals("Fresh", fresh.get(0).getValue().getKey());
    }

    @Test
    void theHotelWideListIsCapped() {
        List<User> many = new ArrayList<>();
        for (int i = 0; i < UserClassification.MAX_ENTRIES + 20; i++) many.add(user(i + 1, "U" + i, null, 0));

        assertEquals(
                UserClassification.MAX_ENTRIES,
                UserClassification.classify(many, "regular", NOW).size());
    }

    @Test
    void theHandlersAreRegisteredAndGated() throws Exception {
        Path main = Path.of("src/main/java/polaris/messages");
        String packets = Files.readString(main.resolve("PacketManager.java")).replaceAll("\\s+", " ");
        String incoming = Files.readString(main.resolve("incoming/Incoming.java"));
        String room = Files.readString(main.resolve("incoming/modtool/RoomUsersClassificationEvent.java"))
                .replaceAll("\\s+", " ");
        String peer = Files.readString(main.resolve("incoming/modtool/PeerUsersClassificationEvent.java"))
                .replaceAll("\\s+", " ");

        assertTrue(incoming.contains("RoomUsersClassificationEvent = 2285;"));
        assertTrue(incoming.contains("PeerUsersClassificationEvent = 1160;"));
        assertTrue(packets.contains(
                "this.registerHandler(Incoming.RoomUsersClassificationEvent, RoomUsersClassificationEvent.class);"));
        assertTrue(packets.contains(
                "this.registerHandler(Incoming.PeerUsersClassificationEvent, PeerUsersClassificationEvent.class);"));
        assertTrue(room.contains("hasPermission(Permission.ACC_AMBASSADOR)) return;"));
        assertTrue(peer.contains("if (!this.client.getUser().hasPermission(Permission.ACC_SUPPORTTOOL)) return;"));
    }
}
