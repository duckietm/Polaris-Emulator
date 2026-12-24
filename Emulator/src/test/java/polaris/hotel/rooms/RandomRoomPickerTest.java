package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;

/** "Random room" and "Find new friends" could lead to an empty, full or locked room, or the one the user is in. */
class RandomRoomPickerTest {
    private static final int CATEGORY = 4;

    private static Room room(int id, RoomState state, int visitors) {
        Room room = mock(Room.class);
        when(room.getId()).thenReturn(id);
        when(room.getState()).thenReturn(state);
        when(room.getUserCount()).thenReturn(visitors);
        when(room.getUsersMax()).thenReturn(10);
        when(room.getCategory()).thenReturn(CATEGORY);
        return room;
    }

    private static User user(Room current) {
        UserInfo info = mock(UserInfo.class);
        when(info.getCurrentRoom()).thenReturn(current);
        User user = mock(User.class);
        when(user.getUserInfo()).thenReturn(info);
        return user;
    }

    private static List<RoomCategory> categories(int id) {
        RoomCategory category = mock(RoomCategory.class);
        when(category.getId()).thenReturn(id);
        return List.of(category);
    }

    @Test
    void onlyAnOpenRoomWithPeopleAndAPlaceLeftIsPicked() {
        Room current = room(1, RoomState.OPEN, 3);
        Room welcoming = room(6, RoomState.OPEN, 9);
        User user = user(current);
        Room banned = room(5, RoomState.OPEN, 3);
        when(banned.isBanned(user)).thenReturn(true);
        List<Room> rooms = List.of(
                current,
                room(2, RoomState.OPEN, 0),
                room(3, RoomState.OPEN, 10),
                room(4, RoomState.LOCKED, 3),
                banned,
                welcoming);

        for (int i = 0; i < 20; i++) {
            assertEquals(
                    welcoming,
                    RandomRoomPicker.pick(rooms, categories(CATEGORY), user).orElseThrow());
        }
    }

    @Test
    void aCategoryTheUserMayNotSeeIsLeftOutButAPublicRoomIsNot() {
        Room room = room(6, RoomState.OPEN, 3);
        User user = user(null);

        assertTrue(RandomRoomPicker.pick(List.of(room), categories(9), user).isEmpty());

        when(room.isPublicRoom()).thenReturn(true);

        assertFalse(RandomRoomPicker.pick(List.of(room), categories(9), user).isEmpty());
    }
}
