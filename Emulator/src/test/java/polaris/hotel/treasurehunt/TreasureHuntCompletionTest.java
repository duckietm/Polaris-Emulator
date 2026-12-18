package polaris.hotel.treasurehunt;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import org.junit.jupiter.api.Test;

/** A hunt pays its reward once: only the find that turns the row to completed. */
class TreasureHuntCompletionTest {

    @Test
    void onlyTheCallThatMarksTheHuntCompletedClaimsIt() throws Exception {
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        when(connection.prepareStatement(anyString())).thenReturn(statement);

        when(statement.executeUpdate()).thenReturn(1);
        assertTrue(TreasureHuntManager.claimCompletion(connection, 1, 2, 100));

        // Already completed (an item added later, or a second find at the same time): nothing changes, no reward.
        when(statement.executeUpdate()).thenReturn(0);
        assertFalse(TreasureHuntManager.claimCompletion(connection, 1, 2, 100));
    }

    @Test
    void theRewardWaitsForTheClaim() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/hotel/treasurehunt/TreasureHuntManager.java"))
                .replaceAll("\\s+", " ");

        assertTrue(source.contains("completedNow = stepsCompleted >= hunt.totalSteps() && claimCompletion("));
        assertTrue(source.contains("AND completed = 0"));
        assertFalse(source.contains("completed = VALUES(completed)"), "saving the steps never lowers completed");
    }
}
