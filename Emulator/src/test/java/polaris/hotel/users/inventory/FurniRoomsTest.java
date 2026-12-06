package polaris.hotel.users.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import polaris.core.ConfigurationManager;
import polaris.hotel.rooms.Room;

class FurniRoomsTest {
    private static final int OWNER = 7;

    @Test
    void picksUpTheOwnersFurniFromALoadedRoom() {
        Room room = mock(Room.class);
        when(room.getUserFurniCount(OWNER)).thenReturn(12);

        FurniRooms.PickUpResult result = FurniRooms.pickUp(true, OWNER, 40, id -> id == 40 ? room : null);

        assertEquals(new FurniRooms.PickUpResult(FurniRooms.OK, 12), result);
        verify(room).ejectUserFurni(OWNER);
    }

    @Test
    void refusesWhileOffAndWhenNothingIsThere() {
        Room room = mock(Room.class);
        when(room.getUserFurniCount(OWNER)).thenReturn(0);

        assertEquals(
                FurniRooms.DISABLED,
                FurniRooms.pickUp(false, OWNER, 40, id -> room).code());
        assertEquals(
                FurniRooms.NOTHING_THERE,
                FurniRooms.pickUp(true, OWNER, 40, id -> room).code());
        assertEquals(
                FurniRooms.NOTHING_THERE,
                FurniRooms.pickUp(true, OWNER, 41, id -> null).code());
        assertEquals(
                FurniRooms.NOTHING_THERE,
                FurniRooms.pickUp(true, OWNER, 0, id -> room).code());
        verify(room, never()).ejectUserFurni(anyInt());
    }

    @Test
    void isOffUntilConfigured() {
        ConfigurationManager config = mock(ConfigurationManager.class);
        assertFalse(FurniRooms.enabled(null));
        assertFalse(FurniRooms.enabled(config));
        when(config.getBoolean(FurniRooms.ENABLED_KEY, false)).thenReturn(true);
        assertTrue(FurniRooms.enabled(config));
    }

    @Test
    void listsTheRoomsTheDatabaseReturns() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        ResultSet set = mock(ResultSet.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(set);
        when(set.next()).thenReturn(true, false);
        when(set.getInt("room_id")).thenReturn(40);
        when(set.getString("name")).thenReturn("Lobby");
        when(set.getString("owner_name")).thenReturn("Ann");
        when(set.getInt("furni_count")).thenReturn(12);

        assertEquals(List.of(new FurniRooms.FurniRoom(40, "Lobby", "Ann", 12)), FurniRooms.load(dataSource, OWNER));
        assertEquals(List.of(), FurniRooms.load(null, OWNER));
    }
}
