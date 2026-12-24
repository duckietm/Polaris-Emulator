package polaris.messages.incoming.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;

/** The "mute all" button follows canMute (rights), so the server has to accept what it shows. */
class RoomMuteAllRightsTest {

    @Test
    void theOwnerAndPeopleWithRightsMayMuteAll() {
        Room room = mock(Room.class);
        User owner = mock(User.class);
        User rights = mock(User.class);
        when(room.isOwner(owner)).thenReturn(true);
        when(room.hasRights(rights)).thenReturn(true);

        assertTrue(RoomMuteEvent.mayMuteAll(room, owner));
        assertTrue(RoomMuteEvent.mayMuteAll(room, rights));
        assertFalse(RoomMuteEvent.mayMuteAll(room, mock(User.class)));
    }

    @Test
    void aTagLosesOneHash() {
        assertEquals("party", RoomSettingsSaveEvent.withoutHash("#party"));
        assertEquals("party", RoomSettingsSaveEvent.withoutHash("party"));
        assertEquals("", RoomSettingsSaveEvent.withoutHash("#"));
    }
}
