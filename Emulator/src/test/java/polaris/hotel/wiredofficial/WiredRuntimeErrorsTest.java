package polaris.hotel.wiredofficial;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.wired.core.WiredErrorLogs;
import polaris.messages.outgoing.MessageComposer;

/** The runtime errors are monitor rows 9 to 12, between Habbo's own rows and the hotel's. */
class WiredRuntimeErrorsTest {
    private final Room room = mock(Room.class);
    private final User owner = user(1);
    private final User builder = user(2);

    WiredRuntimeErrorsTest() {
        when(this.room.getId()).thenReturn(8123);
        when(this.room.getOwnerId()).thenReturn(1);
        when(this.room.getUsers()).thenReturn(List.of(this.owner, this.builder));
        when(this.room.hasRights(any(User.class))).thenReturn(true);
    }

    @AfterEach
    void forget() {
        WiredRuntimeErrors.clear(this.room);
    }

    private static User user(int id) {
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        when(user.getUserInfo().getId()).thenReturn(id);
        return user;
    }

    private List<WiredErrorLogs.Row> rows() {
        return WiredRuntimeErrors.monitorRows(
                this.room,
                List.of(
                        new WiredErrorLogs.Row(8, "LAST_OF_HABBO", "ERROR", 0, -1),
                        new WiredErrorLogs.Row(WiredErrorLogs.FIRST_OWN_ERROR_ID, "OWN", "ERROR", 0, -1)),
                System.currentTimeMillis() + 5);
    }

    @Test
    void theRowsSitBetweenHabbosAndTheHotelsOwn() {
        assertEquals(
                List.of(8, 9, 10, 11, 12, 100),
                this.rows().stream().map(WiredErrorLogs.Row::errorId).toList());
        assertTrue(this.rows().stream().allMatch(row -> row.count() == 0));
    }

    @Test
    void anErrorCountsUntilTheMonitorIsCleared() {
        assertTrue(WiredRuntimeErrors.send(this.room, WiredCinematic.NOT_CONTROLLED_ERROR));
        assertFalse(WiredRuntimeErrors.send(this.room, WiredCinematic.NOT_CONTROLLED_ERROR), "held back");
        assertEquals(1, this.rows().get(2).count());

        WiredRuntimeErrors.clearMonitor(this.room);
        assertEquals(0, this.rows().get(2).count());
        assertFalse(WiredRuntimeErrors.send(this.room, WiredCinematic.NOT_CONTROLLED_ERROR), "still held back");
    }

    @Test
    void theInvitationLimitIsOnlyTheRoomOwnersBusiness() {
        WiredRuntimeErrors.send(this.room, WiredGroupMembership.INVITATION_LIMIT_ERROR);
        verify(this.owner.getClient()).sendResponse(any(MessageComposer.class));
        verify(this.builder.getClient(), never()).sendResponse(any(MessageComposer.class));
    }
}
