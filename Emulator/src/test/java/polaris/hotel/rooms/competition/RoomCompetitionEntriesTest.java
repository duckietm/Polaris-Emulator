package polaris.hotel.rooms.competition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.UserItem;

class RoomCompetitionEntriesTest {
    private static UserItem furni(String name) {
        Item base = mock(Item.class);
        when(base.getName()).thenReturn(name);
        UserItem item = mock(UserItem.class);
        when(item.getBaseItem()).thenReturn(base);
        return item;
    }

    @Test
    void aRequiredWallItemCountsLikeARequiredFloorItem() {
        Set<UserItem> floor = Set.of(furni("chair"));
        Set<UserItem> wall = Set.of(furni("Poster"));
        Room room = mock(Room.class);
        when(room.getFloorItems()).thenReturn(floor);
        when(room.getWallItems()).thenReturn(wall);
        RoomCompetition competition = new RoomCompetition(
                1, "spring", "Spring", List.of("chair", "poster", "lamp"), 3, 100, 200, 200, 300, 0);

        assertEquals(List.of("lamp"), RoomCompetitionManager.getInstance().missingFurni(room, competition));
    }

    @Test
    void aDeletedRoomTakesItsVotesAndThenItsEntryAlong() throws Exception {
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        when(connection.prepareStatement(anyString())).thenReturn(statement);

        RoomCompetitionManager.removeRoom(77, connection);

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(connection, times(2)).prepareStatement(sql.capture());
        assertTrue(sql.getAllValues().get(0).startsWith("DELETE v FROM room_competition_votes"));
        assertTrue(sql.getAllValues().get(1).startsWith("DELETE FROM room_competition_entries"));
        verify(statement, times(2)).setInt(1, 77);
        verify(statement, times(2)).execute();
    }

    @Test
    void deletingARoomCleansItsCompetitionAndEntryListsOnlyHoldRoomsThatExist() throws Exception {
        assertTrue(Files.readString(Path.of("src/main/java/polaris/hotel/rooms/RoomDeleter.java"))
                .contains("RoomCompetitionManager.removeRoom(roomId, connection)"));

        String manager =
                Files.readString(Path.of("src/main/java/polaris/hotel/rooms/competition/RoomCompetitionManager.java"));
        assertEquals(3, manager.split("INNER JOIN rooms r ON r.id = e.room_id", -1).length - 1);
    }
}
