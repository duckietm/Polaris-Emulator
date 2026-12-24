package polaris.messages.incoming.navigator;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.core.TextsManager;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;

/** A group's room and the player's own home room stay, as in the official client. */
class RequestDeleteRoomRefusalTest {

    private static String refusal(boolean group, int ownerId, int homeRoom) {
        return refusal(group, ownerId, homeRoom, false);
    }

    private static String refusal(boolean group, int ownerId, int homeRoom, boolean safetyLocked) {
        Room room = mock(Room.class);
        when(room.getId()).thenReturn(41);
        when(room.getOwnerId()).thenReturn(ownerId);
        when(room.hasGuild()).thenReturn(group);
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        when(user.getUserInfo().getId()).thenReturn(7);
        when(user.getUserInfo().getHomeRoom()).thenReturn(homeRoom);
        user.getUserStats().safetyLocked = safetyLocked;

        TextsManager texts = mock(TextsManager.class);
        when(texts.getValue(anyString(), anyString())).thenAnswer(call -> call.getArgument(1));
        return RequestDeleteRoomEvent.refusal(room, user, texts);
    }

    @Test
    void aGroupRoomAndTheOwnHomeRoomAreRefused() {
        assertNotNull(refusal(true, 7, 0));
        assertNotNull(refusal(false, 7, 41));
    }

    @Test
    void anAccountWithASafetyLockDeletesNothing() {
        assertNotNull(refusal(false, 7, 0, true));
    }

    @Test
    void anotherRoomIsNotRefused() {
        assertNull(refusal(false, 7, 0));
        assertNull(refusal(false, 7, 40));
        assertNull(refusal(false, 8, 41));
    }
}
