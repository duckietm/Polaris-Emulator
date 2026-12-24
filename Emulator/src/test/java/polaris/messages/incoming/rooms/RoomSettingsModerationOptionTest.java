package polaris.messages.incoming.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.hotel.rooms.Room;

/** The official group choices for who may mute, kick and ban: group admins (4), and group admins with rights (5). */
class RoomSettingsModerationOptionTest {
    @Test
    void theOfficialChoicesAreTaken() {
        for (int option : new int[] {0, 1, 2, 4, 5}) assertTrue(RoomSettingsSaveEvent.isModerationOption(option));
        for (int option : new int[] {-1, 3, 6}) assertFalse(RoomSettingsSaveEvent.isModerationOption(option));
    }

    @Test
    void theGroupChoicesNeedAGroup() {
        Room room = mock(Room.class);

        assertEquals(0, RoomSettingsSaveEvent.moderationOption(4, room));
        assertEquals(1, RoomSettingsSaveEvent.moderationOption(5, room));

        when(room.hasGuild()).thenReturn(true);

        assertEquals(4, RoomSettingsSaveEvent.moderationOption(4, room));
        assertEquals(5, RoomSettingsSaveEvent.moderationOption(5, room));
        assertEquals(2, RoomSettingsSaveEvent.moderationOption(2, room));
    }
}
