package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;

class RoomManagerRoomCountTest {
    private static User user(int id) {
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        when(user.getUserInfo()).thenReturn(info);
        when(info.getId()).thenReturn(id);
        return user;
    }

    @Test
    void roomsThatAreNotLoadedCountForTheLimit() throws Exception {
        RoomJdbcTestSupport.RecordingDataSource dataSource = new RoomJdbcTestSupport.RecordingDataSource();
        dataSource.rows(
                sql -> sql.equals(RoomRepository.COUNT_OWNED_ROOMS_SQL) ? List.of(Map.of("COUNT(*)", 30)) : List.of());
        try (RoomJdbcTestSupport.InstalledDatabase _ = RoomJdbcTestSupport.install(dataSource)) {
            RoomManager manager = new RoomManager(false);

            assertEquals(30, manager.countRoomsForUser(user(7)));

            RoomJdbcTestSupport.SqlCall count = dataSource.calls().stream()
                    .filter(call -> call.sql().equals(RoomRepository.COUNT_OWNED_ROOMS_SQL))
                    .findFirst()
                    .orElseThrow();
            assertEquals(Map.of(1, 7), count.parameters());
        }
    }

    @Test
    void anUnreadableDatabaseFallsBackToTheLoadedRooms() throws Exception {
        RoomJdbcTestSupport.RecordingDataSource dataSource = new RoomJdbcTestSupport.RecordingDataSource();
        dataSource.failQueries(true);
        try (RoomJdbcTestSupport.InstalledDatabase _ = RoomJdbcTestSupport.install(dataSource)) {
            assertEquals(0, new RoomManager(false).countRoomsForUser(user(7)));
        }
    }

    @Test
    void everyRoomLimitCheckCountsFromTheDatabase() throws Exception {
        for (String file : new String[] {
            "hotel/catalog/layouts/RoomBundleLayout.java",
            "messages/incoming/catalog/CatalogPurchaseApplicationService.java",
            "messages/incoming/navigator/RequestCreateRoomEvent.java",
            "messages/incoming/navigator/RequestCanCreateRoomEvent.java",
            "messages/rcon/GiveRoom.java"
        }) {
            String source = Files.readString(Path.of("src/main/java/polaris/" + file));
            assertTrue(source.contains("countRoomsForUser("), file);
        }
    }
}
