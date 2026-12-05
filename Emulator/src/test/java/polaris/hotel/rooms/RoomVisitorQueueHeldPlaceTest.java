package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.messages.outgoing.rooms.RoomQueueStatusMessage;

/**
 * The full room's line: a freed place is held for the waiter forwarded to it, and a waiter who enters another room
 * leaves every line, so no later turn forwards them out of it.
 */
class RoomVisitorQueueHeldPlaceTest {
    private static final int ROOM_ID = 9_101;
    private static final int OTHER_ROOM_ID = 9_102;

    private final Room room = room(ROOM_ID);
    private final Room other = room(OTHER_ROOM_ID);

    @AfterEach
    void clear() {
        RoomVisitorQueueSupport.clear(this.room);
        RoomVisitorQueueSupport.clear(this.other);
    }

    @Test
    void aHeldPlaceCountsAsTakenForOthersAndLetsItsWaiterIn() {
        when(this.room.getUserCount()).thenReturn(9);
        when(this.room.getUsersMax()).thenReturn(10);
        RoomVisitorQueueSupport.holdPlace(this.room, 8, 1_000L);

        assertEquals(1, RoomVisitorQueueSupport.heldPlaces(this.room, 1_000L));
        assertTrue(RoomVisitorQueueSupport.hasHeldPlace(this.room, 8, 1_000L));
        assertFalse(RoomVisitorQueueSupport.hasHeldPlace(this.room, 7, 1_000L));

        // The waiter walks in although nine plus the held place fill the room.
        assertFalse(new RoomManager(false).queuedBecauseFull(user(8), this.room));
    }

    @Test
    void aHeldPlaceRunsOut() {
        RoomVisitorQueueSupport.holdPlace(this.room, 8, 1_000L);
        long later = 1_000L + RoomVisitorQueueSupport.HELD_PLACE_MS;

        assertFalse(RoomVisitorQueueSupport.hasHeldPlace(this.room, 8, later));
        assertEquals(0, RoomVisitorQueueSupport.heldPlaces(this.room, later));
    }

    @Test
    void enteringAnotherRoomLeavesEveryLineAndGivesBackHeldPlaces() {
        User waiter = user(8);
        enqueueQuietly(this.room, 8);
        RoomVisitorQueueSupport.holdPlace(this.other, 8, 1_000L);

        List<Integer> changed = RoomVisitorQueueSupport.leaveAll(waiter, 4_242);

        assertTrue(changed.contains(ROOM_ID));
        assertTrue(changed.contains(OTHER_ROOM_ID));
        assertFalse(RoomVisitorQueueSupport.isQueued(this.room, waiter));
        assertEquals(0, RoomVisitorQueueSupport.heldPlaces(this.other, 1_000L));
    }

    @Test
    void walkingIntoTheHeldRoomUsesUpThePlace() {
        User waiter = user(8);
        RoomVisitorQueueSupport.holdPlace(this.room, 8, 1_000L);

        List<Integer> changed = RoomVisitorQueueSupport.leaveAll(waiter, ROOM_ID);

        assertTrue(changed.isEmpty(), "the room they walked into has nothing to tell its line");
        assertEquals(0, RoomVisitorQueueSupport.heldPlaces(this.room, 1_000L));
    }

    /** Puts a user in the line without the position broadcast, which needs a running hotel. */
    private static void enqueueQuietly(Room room, int userId) {
        RoomVisitorQueueSupport.clear(room);
        try {
            java.lang.reflect.Field field = RoomVisitorQueueSupport.class.getDeclaredField("QUEUES");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            java.util.Map<Integer, java.util.Map<Integer, Integer>> queues =
                    (java.util.Map<Integer, java.util.Map<Integer, Integer>>) field.get(null);
            java.util.Map<Integer, Integer> line = new java.util.LinkedHashMap<>();
            line.put(userId, RoomQueueStatusMessage.TARGET_VISITOR);
            queues.put(room.getId(), line);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static Room room(int id) {
        Room room = mock(Room.class);
        when(room.getId()).thenReturn(id);
        return room;
    }

    private static User user(int id) {
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(id);
        when(user.getUserInfo()).thenReturn(info);
        when(user.getClient()).thenReturn(mock(GameClient.class));
        return user;
    }
}
