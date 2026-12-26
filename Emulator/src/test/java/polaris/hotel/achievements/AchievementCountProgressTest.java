package polaris.hotel.achievements;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.database.Database;
import polaris.hotel.GameEnvironment;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;
import polaris.hotel.users.UserStats;

/**
 * The counting achievements behind furni placement: the progress is read from the online user's stats, and only the
 * difference with the furni they now own is awarded.
 */
class AchievementCountProgressTest {

    private static final int USER_ID = 7;

    private static UserManager userManagerWith(User user) {
        UserManager userManager = mock(UserManager.class);
        when(userManager.getUser(USER_ID)).thenReturn(user);
        return userManager;
    }

    /** An online user whose stats already hold {@code progress} for the achievement. */
    private static User onlineUser(Achievement achievement, int progress) {
        UserStats stats = mock(UserStats.class);
        when(stats.getAchievementProgress(achievement)).thenReturn(progress);

        // Present for the lookup, but never awarded: progressAchievement stops before it touches the database.
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(0);

        User user = mock(User.class);
        when(user.getUserStats()).thenReturn(stats);
        when(user.getUserInfo()).thenReturn(info);
        when(user.isOnline()).thenReturn(false);
        return user;
    }

    private static MockedStatic<Emulator> emulatorWith(UserManager userManager) {
        GameEnvironment environment = mock(GameEnvironment.class);
        when(environment.getUserManager()).thenReturn(userManager);

        MockedStatic<Emulator> emulator = mockStatic(Emulator.class);
        emulator.when(Emulator::getGameEnvironment).thenReturn(environment);
        return emulator;
    }

    @Test
    void readsAnOnlineUsersProgressFromMemory() {
        Achievement achievement = mock(Achievement.class);
        UserManager userManager = userManagerWith(onlineUser(achievement, 12));

        try (MockedStatic<Emulator> _ = emulatorWith(userManager)) {
            assertEquals(12, AchievementManager.getAchievementProgress(USER_ID, achievement));
        }
    }

    @Test
    void readsNothingForAnUnknownAchievementOrUser() {
        UserManager userManager = userManagerWith(null);

        try (MockedStatic<Emulator> _ = emulatorWith(userManager)) {
            assertEquals(0, AchievementManager.getAchievementProgress(USER_ID, null));
            assertEquals(0, AchievementManager.getAchievementProgress(0, mock(Achievement.class)));
        }

        verify(userManager, never()).getUser(USER_ID);
    }

    @Test
    void awardsOnlyTheDifferenceWithTheProgressAlreadyHeld() {
        Achievement achievement = mock(Achievement.class);
        UserManager userManager = userManagerWith(onlineUser(achievement, 3));

        try (MockedStatic<Emulator> _ = emulatorWith(userManager)) {
            AchievementManager.progressCountAchievement(USER_ID, achievement, 5);
        }

        // Once to read the progress, once more to award the two furni that are not counted yet.
        verify(userManager, times(2)).getUser(USER_ID);
    }

    @Test
    void awardsNothingWhenTheCountIsAlreadyReached() {
        Achievement achievement = mock(Achievement.class);
        UserManager userManager = userManagerWith(onlineUser(achievement, 5));

        try (MockedStatic<Emulator> _ = emulatorWith(userManager)) {
            AchievementManager.progressCountAchievement(USER_ID, achievement, 5);
            AchievementManager.progressCountAchievement(USER_ID, achievement, 2);
        }

        // Two reads, no award: re-placing furni must not count the same item twice.
        verify(userManager, times(2)).getUser(USER_ID);
    }

    @Test
    void raisesTheQueueOfAnOfflineUserToWhatIsMissing() throws Exception {
        ResultSet saved = mock(ResultSet.class);
        when(saved.next()).thenReturn(true);
        when(saved.getInt("progress")).thenReturn(3);
        PreparedStatement read = mock(PreparedStatement.class);
        when(read.executeQuery()).thenReturn(saved);
        PreparedStatement queue = mock(PreparedStatement.class);
        Connection connection = mock(Connection.class);
        when(connection.prepareStatement(contains("SELECT progress FROM users_achievements ")))
                .thenReturn(read);
        when(connection.prepareStatement(contains("amount = GREATEST(amount, ?)")))
                .thenReturn(queue);
        HikariDataSource dataSource = mock(HikariDataSource.class);
        when(dataSource.getConnection()).thenReturn(connection);
        Database database = mock(Database.class);
        when(database.getDataSource()).thenReturn(dataSource);

        try (MockedStatic<Emulator> emulator = emulatorWith(userManagerWith(null))) {
            emulator.when(Emulator::getDatabase).thenReturn(database);
            AchievementManager.progressCountAchievement(USER_ID, mock(Achievement.class), 5);
        }

        verify(queue).setInt(1, USER_ID);
        verify(queue).setInt(3, 2);
        verify(queue).setInt(4, 2);
        verify(queue).execute();
    }

    @Test
    void theFirstFurniOfAUserWithoutARowCountsOnce() {
        // An online user without a row reads -1: the first furni counted as two.
        assertEquals(1, AchievementManager.countDifference(1, -1));
        assertEquals(0, AchievementManager.countDifference(3, 3));
        assertEquals(3, AchievementManager.countDifference(5, 2));
    }
}
