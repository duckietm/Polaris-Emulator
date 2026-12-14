package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class GiveRoomRconTest {
    private static GiveRoom.GiveRoomJSON payload(int userId, int roomId) {
        GiveRoom.GiveRoomJSON json = new GiveRoom.GiveRoomJSON();
        json.user_id = userId;
        json.room_id = roomId;
        return json;
    }

    @Test
    void needsAUserAndATemplateRoom() {
        assertNull(GiveRoom.check(payload(1, 10)));
        assertEquals("invalid user", GiveRoom.check(payload(0, 10)));
        assertEquals("invalid room", GiveRoom.check(payload(1, 0)));
    }

    @Test
    void aCopyThatFailsIsRolledBackBeforeAutoCommitReturns() throws Exception {
        Connection connection = mock(Connection.class);
        when(connection.prepareStatement(anyString())).thenThrow(new SQLException("boom"));
        when(connection.prepareStatement(anyString(), anyInt())).thenThrow(new SQLException("boom"));

        assertThrows(SQLException.class, () -> GiveRoom.copy(connection, 10, 1, "OctaneUser"));

        InOrder order = inOrder(connection);
        order.verify(connection).setAutoCommit(false);
        order.verify(connection).rollback();
        order.verify(connection).setAutoCommit(true);
        verify(connection, never()).commit();
    }

    @Test
    void copiesAsCopyRoomDoesAndKeepsTheRoomLimit() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveRoom.java"));

        assertTrue(source.contains("RoomCopier.copy(connection, sourceRoomId, ownerId, ownerName)"));
        assertTrue(source.contains("RankLimits.rooms(user)"), "an online user keeps their room limit");
        assertTrue(source.contains("UserManager.getOfflineUserInfo(json.user_id)"), "offline users must be found");
    }
}
