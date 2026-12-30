package polaris.database.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.achievements.Achievement;

/** The website reports SnowStorm to the hotel by these names, and the badges are named after them. */
class OfficialSnowStormAchievementsMigrationContractTest {
    private static final Path MIGRATION =
            Path.of("src/main/resources/db/migration/V20261230100000__official_snowstorm_achievements.sql");
    private static final List<String> OFFICIAL = List.of("SnowStormWin_", "SnowStormHit_", "SnowStormThrow_");

    @Test
    void eachOfficialAchievementHasTenLevelsAndIsAddedOnlyWhereItIsMissing() throws IOException {
        String sql = Files.readString(MIGRATION);

        for (String name : OFFICIAL) {
            assertTrue(sql.contains("SELECT '" + name + "' AS `name`, 'games' AS `category`, 1 AS `level`"), name);
            assertEquals(9, sql.split("UNION ALL SELECT '" + name + "', 'games', ", -1).length - 1, name);
            assertTrue(
                    sql.contains("WHERE NOT EXISTS (SELECT 1 FROM `achievements` WHERE `name` = '" + name + "');"),
                    name);
        }
        assertEquals("ACH_SnowStormHit_10", Achievement.badgeCode("SnowStormHit_", 10));
    }

    @Test
    void theWinsAreTakenOverBeforeTheOldAchievementsAreArchived() throws IOException {
        String sql = Files.readString(MIGRATION);

        assertTrue(sql.indexOf("INSERT INTO `users_achievements_queue`") < sql.indexOf("DELETE queued"));
        assertTrue(sql.indexOf("DELETE queued") < sql.indexOf("SET `state` = 2"));
        assertTrue(sql.contains("WHERE `name` = 'SnowStormWinner' AND `state` = 1"));
        assertFalse(sql.contains("DELETE FROM `achievements`"));
        assertFalse(sql.contains("users_badges"));
    }
}
