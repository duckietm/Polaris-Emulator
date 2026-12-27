package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import org.junit.jupiter.api.Test;
import polaris.messages.ServerMessage;

class RoomPromotionManagerEndTest {
    @Test
    void endingWithoutARunningPromotionClearsTheFlagAndReportsNothingToBroadcast() {
        RoomPromotionManager manager = new RoomPromotionManager(null, () -> 42);
        manager.setPromoted(true);

        assertFalse(manager.endPromotion(1_700_000_000));
        assertFalse(manager.getPromotedFlag());
        assertNull(manager.getPromotion());
    }

    @Test
    void anEventLeavesTheRoomOnceWhenItsTimeIsUp() throws Exception {
        Room room = mock(Room.class);
        RoomPromotionManager manager = new RoomPromotionManager(room, () -> 42);
        when(room.getPromotionManager()).thenReturn(manager);
        Field field = RoomPromotionManager.class.getDeclaredField("promotion");
        field.setAccessible(true);
        field.set(manager, new RoomPromotion(room, "Party", "", 1_000, 100, 1));
        RoomCycleManager cycle = new RoomCycleManager(room);

        cycle.processEventExpiry(999_999L);
        verify(room, never()).sendComposer(any(ServerMessage.class));
        assertNotNull(manager.getPromotion());

        cycle.processEventExpiry(1_000_000L);
        cycle.processEventExpiry(1_000_500L);
        verify(room, times(1)).sendComposer(any(ServerMessage.class));
        assertNull(manager.getPromotion());
    }

    @Test
    void anExtendedEventStays() throws Exception {
        RoomPromotionManager manager = new RoomPromotionManager(null, () -> 42);
        RoomPromotion promotion = new RoomPromotion(null, "Party", "", 1_000, 100, 1);
        Field field = RoomPromotionManager.class.getDeclaredField("promotion");
        field.setAccessible(true);
        field.set(manager, promotion);
        promotion.addEndTimestamp(120 * 60);

        assertFalse(manager.expirePromotion(1_000));
        assertNotNull(manager.getPromotion());
    }
}
