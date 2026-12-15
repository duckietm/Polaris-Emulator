package polaris.hotel.games;

import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.hotel.games.battlebanzai.BattleBanzaiGame;
import polaris.hotel.games.freeze.FreezeGame;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;

/** Stepping on a team gate of one game used to leave a player of another game a member of both. */
class LeaveOtherGameTest {

    @Test
    void aPlayerOfAnotherGameLeavesItFirst() {
        Room room = mock(Room.class);
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        Game banzai = mock(Game.class);
        when(user.getUserInfo().getCurrentGame()).thenAnswer(_ -> BattleBanzaiGame.class);
        when(room.getGame(BattleBanzaiGame.class)).thenReturn(banzai);

        Game.leaveOtherGame(room, user, FreezeGame.class);

        verify(banzai).removeUser(user);
    }

    @Test
    void aPlayerOfTheSameGameIsLeftAlone() {
        Room room = mock(Room.class);
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        Game freeze = mock(Game.class);
        when(user.getUserInfo().getCurrentGame()).thenAnswer(_ -> FreezeGame.class);
        when(room.getGame(FreezeGame.class)).thenReturn(freeze);

        Game.leaveOtherGame(room, user, FreezeGame.class);

        verify(freeze, never()).removeUser(user);
    }
}
