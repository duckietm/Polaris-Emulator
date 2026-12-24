package polaris.hotel.users.subscriptions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.HashSet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserStats;

/** Someone without the club saw "very soon" as the next payday, because the date was only sent to members. */
class PaydayForNonMemberTest {
    private static final int NOW = 1_700_000_000;

    private final boolean enabled = SubscriptionClub.HC_PAYDAY_ENABLED;
    private final int nextDate = SubscriptionClub.HC_PAYDAY_NEXT_DATE;

    @AfterEach
    void restore() {
        SubscriptionClub.HC_PAYDAY_ENABLED = this.enabled;
        SubscriptionClub.HC_PAYDAY_NEXT_DATE = this.nextDate;
    }

    private static int minutesFor(int nextDate) {
        SubscriptionClub.HC_PAYDAY_ENABLED = true;
        SubscriptionClub.HC_PAYDAY_NEXT_DATE = nextDate;
        UserStats stats = mock(UserStats.class);
        stats.subscriptions = new HashSet<>();
        UserInfo user = mock(UserInfo.class);
        when(user.getUserStats()).thenReturn(stats);

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getIntUnixTimestamp).thenReturn(NOW);
            var payday = SubscriptionClub.calculatePayday(user);
            assertEquals(0, payday.getCreditRewardForMonthlySpent() + payday.getCreditRewardForStreakBonus());
            return payday.getTimeUntilPayday();
        }
    }

    @Test
    void theNextPaydayIsShownWithoutTheClub() {
        assertEquals(3 * 24 * 60, minutesFor(NOW + 3 * 24 * 60 * 60));
    }

    @Test
    void aPaydayThatIsDueIsNeverNegative() {
        assertTrue(minutesFor(NOW - 600) == 0);
    }
}
