package polaris.hotel.commands;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.permissions.Rank;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;

/** Currency and subscription commands may give to anyone, but only take from users the staff member may act on. */
class CommandTakingGuardTest {

    private static UserInfo info(int id, int rankId) {
        Rank rank = mock(Rank.class);
        when(rank.getId()).thenReturn(rankId);
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(id);
        when(info.getRank()).thenReturn(rank);
        return info;
    }

    private static User staff(int id, int rankId) {
        UserInfo info = info(id, rankId);
        User user = mock(User.class);
        when(user.getUserInfo()).thenReturn(info);
        return user;
    }

    @Test
    void givingIsNeverRefused() {
        assertFalse(CommandTargetGuard.refuseTaking(staff(1, 5), info(2, 7), 100));
    }

    @Test
    void takingFromALowerRankOrOneselfIsAllowed() {
        assertFalse(CommandTargetGuard.refuseTaking(staff(1, 5), info(2, 1), -100));
        assertFalse(CommandTargetGuard.refuseTaking(staff(1, 5), info(1, 5), -100));
    }

    @Test
    void massCommandsGiveToEveryoneAndTakeOnlyFromLowerRanksOrOneself() {
        User staff = staff(1, 5);

        assertTrue(CommandTargetGuard.mayChangeAmount(staff, staff(2, 7), 10));
        assertTrue(CommandTargetGuard.mayChangeAmount(staff, staff(3, 1), -10));
        assertTrue(CommandTargetGuard.mayChangeAmount(staff, staff, -10));
    }

    @Test
    void everyMassAndRoomCurrencyCommandAsksTheGuard() throws Exception {
        Path base = Path.of("src/main/java/polaris/hotel/commands");

        for (String command : List.of(
                "MassCreditsCommand.java",
                "MassPointsCommand.java",
                "MassPixelsCommand.java",
                "RoomCreditsCommand.java",
                "RoomPointsCommand.java",
                "RoomPixelsCommand.java")) {
            assertTrue(
                    Files.readString(base.resolve(command)).contains("CommandTargetGuard.mayChangeAmount("),
                    command + " must not take from a higher rank");
        }
    }

    @Test
    void everyCurrencyAndSubscriptionCommandAsksTheGuard() throws Exception {
        Path base = Path.of("src/main/java/polaris/hotel/commands");

        for (String command :
                List.of("CreditsCommand.java", "PointsCommand.java", "PixelCommand.java", "SubscriptionCommand.java")) {
            assertTrue(
                    Files.readString(base.resolve(command)).contains("CommandTargetGuard.refuseTaking("),
                    command + " must refuse taking from a higher rank");
        }
    }
}
