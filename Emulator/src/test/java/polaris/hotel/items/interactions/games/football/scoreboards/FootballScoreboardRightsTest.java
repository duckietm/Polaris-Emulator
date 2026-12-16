package polaris.hotel.items.interactions.games.football.scoreboards;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;

class FootballScoreboardRightsTest {
    @Test
    void onlyPlayersWithRightsChangeTheScore() {
        Room room = mock(Room.class);
        User visitor = mock(User.class);
        User builder = mock(User.class);
        User staff = mock(User.class);
        when(room.hasRights(builder)).thenReturn(true);
        when(staff.hasPermission(Permission.ACC_ANYROOMOWNER)).thenReturn(true);

        assertFalse(InteractionFootballScoreboard.mayChangeScore(client(visitor), room));
        assertTrue(InteractionFootballScoreboard.mayChangeScore(client(builder), room));
        assertTrue(InteractionFootballScoreboard.mayChangeScore(client(staff), room));
    }

    private static GameClient client(User user) {
        GameClient client = mock(GameClient.class);
        when(client.getUser()).thenReturn(user);
        return client;
    }
}
