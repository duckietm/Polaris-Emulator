package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import polaris.hotel.rooms.RoomManager;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.subscriptions.Subscription;

class RconRoomLimitTest {
    private int user;
    private int club;

    @BeforeEach
    void limits() {
        user = RoomManager.MAXIMUM_ROOMS_USER;
        club = RoomManager.MAXIMUM_ROOMS_HC;
        RoomManager.MAXIMUM_ROOMS_USER = 25;
        RoomManager.MAXIMUM_ROOMS_HC = 35;
    }

    @AfterEach
    void restore() {
        RoomManager.MAXIMUM_ROOMS_USER = user;
        RoomManager.MAXIMUM_ROOMS_HC = club;
    }

    private static boolean reached(int ownedRooms, boolean activeClub) throws Exception {
        Connection connection = mock(Connection.class);
        PreparedStatement count = mock(PreparedStatement.class);
        PreparedStatement clubQuery = mock(PreparedStatement.class);
        ResultSet counted = mock(ResultSet.class);
        ResultSet clubRow = mock(ResultSet.class);
        when(connection.prepareStatement(RconRoomLimit.COUNT_ROOMS_SQL)).thenReturn(count);
        when(connection.prepareStatement(RconRoomLimit.ACTIVE_CLUB_SQL)).thenReturn(clubQuery);
        when(count.executeQuery()).thenReturn(counted);
        when(clubQuery.executeQuery()).thenReturn(clubRow);
        when(counted.next()).thenReturn(true);
        when(counted.getInt(1)).thenReturn(ownedRooms);
        when(clubRow.next()).thenReturn(activeClub);
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(7);

        boolean reached = RconRoomLimit.reached(connection, info, 1000);
        verify(count).setInt(1, 7);
        verify(clubQuery).setString(2, Subscription.CLUB);
        verify(clubQuery).setInt(3, 1000);
        return reached;
    }

    @Test
    void anOfflineUserIsHeldToTheLimitTheyWouldHaveOnline() throws Exception {
        assertFalse(reached(24, false));
        assertTrue(reached(25, false));
        assertFalse(reached(25, true), "Habbo Club raises the limit");
        assertTrue(reached(35, true));
    }

    @Test
    void bothRoomCommandsCheckOfflineUsers() throws Exception {
        for (String file : new String[] {"GiveRoom.java", "SendRoomBundle.java"}) {
            String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/" + file));
            assertTrue(source.contains("RconRoomLimit.offlineLimitReached(info)"), file);
        }
    }
}
