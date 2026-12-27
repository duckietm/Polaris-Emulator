package polaris.hotel.items.interactions;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.TraxManager;
import polaris.hotel.users.User;

/** Who may switch the jukebox, and which song it starts at. */
class InteractionJukeBoxUseTest {
    private static final int OWNER = 5;

    private final Room room = mock(Room.class);
    private final TraxManager trax = mock(TraxManager.class);
    private final GameClient client = mock(GameClient.class, RETURNS_DEEP_STUBS);
    private final User user = mock(User.class, RETURNS_DEEP_STUBS);

    private void use(int userId, boolean rights, Object... state) throws Exception {
        when(this.room.getTraxManager()).thenReturn(this.trax);
        when(this.client.getUser()).thenReturn(this.user);
        when(this.user.getUserInfo().getId()).thenReturn(userId);
        when(this.room.hasRights(this.user)).thenReturn(rights);

        new InteractionJukeBox(1, OWNER, mock(Item.class), "0", 0, 0).onClick(this.client, this.room, state);
    }

    @Test
    void aControllerSwitchesItWithoutTheWindow() throws Exception {
        this.use(9, true, -2);
        verify(this.trax).toggle(0, this.user);
    }

    @Test
    void theSelectedSongIsTheOneAskedFor() throws Exception {
        this.use(9, true, 3);
        verify(this.trax).toggle(3, this.user);
    }

    @Test
    void theOwnerOfTheJukeboxNeedsNoRoomRights() throws Exception {
        this.use(OWNER, false, 0);
        verify(this.trax).toggle(0, this.user);
    }

    @Test
    void aVisitorCannotSwitchIt() throws Exception {
        this.use(9, false, 0);
        verify(this.trax, never()).toggle(anyInt(), any());
    }

    @Test
    void openingTheWindowSwitchesNothing() throws Exception {
        this.use(9, true, -1);
        verify(this.trax, never()).toggle(anyInt(), any());
    }
}
