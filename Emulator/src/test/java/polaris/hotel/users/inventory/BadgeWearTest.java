package polaris.hotel.users.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.users.User;
import polaris.hotel.users.UserBadge;
import polaris.threading.ThreadPooling;

/** Wearing badges writes each changed badge once, so no older write can put a worn badge back to slot 0. */
class BadgeWearTest {
    @Test
    void onlyChangedBadgesAreWrittenAndOnlyOnce() {
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        UserBadge kept = new UserBadge(1, "ACH_A", 1, user);
        UserBadge moved = new UserBadge(2, "ACH_B", 2, user);
        UserBadge removed = new UserBadge(3, "ACH_C", 3, user);
        BadgesComponent badges = mock(BadgesComponent.class, CALLS_REAL_METHODS);
        org.mockito.Mockito.doReturn(new ArrayList<>(List.of(kept, moved, removed)))
                .when(badges)
                .getBadgesSnapshot();
        ThreadPooling threading = mock(ThreadPooling.class);

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getThreading).thenReturn(threading);
            badges.wear(Map.of(kept, 1, moved, 4));
        }

        assertEquals(List.of(1, 4, 0), List.of(kept.getSlot(), moved.getSlot(), removed.getSlot()));
        verify(threading, never()).run(kept);
        verify(threading).run(moved);
        verify(threading).run(removed);
        verify(threading, org.mockito.Mockito.times(2)).run(any(Runnable.class));
    }
}
