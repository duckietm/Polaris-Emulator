package polaris.database.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The report topics get their official numbers, but only in a hotel that never touched the shipped ones. */
class OfficialReportTopicsMigrationContractTest {
    private static final Path MIGRATION =
            Path.of("src/main/resources/db/migration/V20261227120000__official_report_topics.sql");

    @Test
    void aHotelsOwnTopicsAreLeftAlone() throws Exception {
        List<String> writes = Arrays.stream(Files.readString(MIGRATION).split(";"))
                .map(statement -> statement.replaceAll("(?m)^--.*$", "").strip())
                .filter(statement -> statement.startsWith("INSERT") || statement.startsWith("DELETE"))
                .toList();

        assertEquals(4, writes.size());
        for (String write : writes) assertTrue(write.contains("WHERE @polaris_cfh_untouched = 1"), write);
    }

    @Test
    void theNumbersOnlyModeratorsUseAreNoTopicToPick() throws Exception {
        String sql = Files.readString(MIGRATION);

        assertTrue(!sql.contains("SELECT 27,") && !sql.contains("SELECT 28,"));
        assertTrue(sql.contains("SELECT 21, 5, 'violent.selfharm', 'Self-harm', 'mods', 0"));
    }
}
