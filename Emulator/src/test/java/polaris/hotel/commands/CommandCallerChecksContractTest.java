package polaris.hotel.commands;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Checks that belong to the one who runs a command, and commands that work without a room. */
class CommandCallerChecksContractTest {
    private static final Path COMMANDS = Path.of("src/main/java/polaris/hotel/commands");

    @Test
    void profilePicturesOfAHigherRankAreLeftAlone() throws Exception {
        String command = Files.readString(COMMANDS.resolve("ProfileImageCommand.java"));

        int guard = command.indexOf("CommandTargetGuard.refuse(staff, target)");
        int action = command.indexOf("switch (action)");
        assertTrue(guard > 0 && action > guard);
    }

    @Test
    void mimickingRestrictedClothingIsTheMimickersPermission() throws Exception {
        String command = Files.readString(COMMANDS.resolve("MimicCommand.java"));

        assertTrue(command.contains("!gameClient.getUser().hasPermission(\"acc_mimic_unredeemed\")"));
        assertFalse(command.contains("!user.hasPermission(\"acc_mimic_unredeemed\")"));
    }

    @Test
    void redeemWorksOutsideARoom() throws Exception {
        String command = Files.readString(COMMANDS.resolve("RedeemCommand.java"));

        assertTrue(command.contains("room != null && room.getActiveTradeForUser(user) != null"));
        assertFalse(command.contains("getCurrentRoom().getActiveTradeForUser"));
    }
}
