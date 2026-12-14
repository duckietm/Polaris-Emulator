package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class GiveRespectContractTest {
    private static String giveRespectSource() throws Exception {
        return Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveRespect.java"));
    }

    @Test
    void offlineRespectGrantBindsGivenAndReceivedToMatchingColumns() throws Exception {
        String source = giveRespectSource();

        assertTrue(
                source.contains("statement.setInt(1, object.respect_given);"),
                "respects_given must be incremented with respect_given");
        assertTrue(
                source.contains("statement.setInt(2, object.respect_received);"),
                "respects_received must be incremented with respect_received");
        assertTrue(
                source.contains("RconGrantGuard.validateNonNegativeAmount"),
                "RCON respect grants must reject negative values");
        assertTrue(
                source.contains("statement.executeUpdate() == 0"),
                "Offline RCON respect grants must report missing users when the UPDATE changes no rows");
    }

    @Test
    void countersStopAtTheLargestIntInsteadOfTurningNegative() {
        assertEquals(15, GiveRespect.add(10, 5));
        assertEquals(Integer.MAX_VALUE, GiveRespect.add(Integer.MAX_VALUE - 1, 1_000_000));
    }

    @Test
    void anOnlineGrantIsSavedAtOnceAndNeedsNoClient() throws Exception {
        String source = giveRespectSource();

        assertTrue(source.contains("stats.run();"), "an online grant must not live only in memory");
        assertTrue(source.contains("user.getClient() != null"), "a user without a client must not crash the grant");
        assertTrue(source.contains("LEAST(respects_received + ?, 2147483647)"), "offline counters must not overflow");
        assertTrue(source.contains("\"failed to give respect\""), "a database failure must say so");
    }
}
