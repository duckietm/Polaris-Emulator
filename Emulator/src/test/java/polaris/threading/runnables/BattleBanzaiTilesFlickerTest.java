package polaris.threading.runnables;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import polaris.hotel.games.GameTeamColors;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.UserItem;

class BattleBanzaiTilesFlickerTest {
    @Test
    void aFlickerOfAGameStartedAgainLeavesTheTilesAlone() {
        Room room = mock(Room.class);
        UserItem tile = mock(UserItem.class);
        Set<UserItem> tiles = new HashSet<>();
        tiles.add(tile);

        new BattleBanzaiTilesFlicker(tiles, GameTeamColors.RED, room, () -> false).run();

        verifyNoInteractions(room, tile);
    }
}
