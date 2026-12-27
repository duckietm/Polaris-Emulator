package polaris.database.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** Every task of the shipped citizenship track is an achievement level the shipped database has. */
class CitizenshipLevelTwoMigrationContractTest {
    private static final Path MIGRATIONS = Path.of("src/main/resources/db/migration");
    private static final String REPAIRED = "RoomEntry,AllTimeHotelPresence";
    private static final Pattern LEVEL =
            Pattern.compile("\\(\\d+, 'citizenship', (\\d), '([^']*)', '([^']*)', '[^']*', '[^']*', '[^']*'\\)");

    @Test
    void onlyTheShippedRowIsRepaired() throws Exception {
        String sql = Files.readString(MIGRATIONS.resolve("V20261226160000__citizenship_level_two_tasks.sql"));

        assertEquals(1, sql.split("UPDATE `", -1).length - 1);
        assertTrue(sql.contains("SET `achievement_ids` = '" + REPAIRED + "'"));
        assertTrue(
                sql.contains("`level` = 2 AND `achievement_ids` = '445' AND `achievement_levels` = '2,1'"),
                "a hotel's own row stays");
    }

    @Test
    void everyCitizenshipLevelCanBeCompleted() throws Exception {
        String base = Files.readString(MIGRATIONS.resolve("V20260518000000__base_database.sql"));
        String achievements = base.substring(
                base.indexOf("INSERT INTO `achievements` "), base.indexOf("CREATE TABLE `achievements_talents`"));
        Matcher level = LEVEL.matcher(base);
        int levels = 0;

        while (level.find()) {
            String[] tasks = (level.group(1).equals("2") ? REPAIRED : level.group(2)).split(",");
            String[] needed = level.group(3).split(",");

            assertEquals(tasks.length, needed.length, "level " + level.group(1));
            for (int i = 0; i < tasks.length; i++) {
                assertTrue(
                        hasLevel(achievements, tasks[i], needed[i]),
                        "level " + level.group(1) + " asks for " + tasks[i] + " " + needed[i]);
            }
            levels++;
        }

        assertEquals(4, levels);
    }

    private static boolean hasLevel(String achievements, String task, String level) {
        String name = task;
        if (task.chars().allMatch(Character::isDigit)) {
            Matcher row = Pattern.compile("\\(" + task + ", '(\\w+)'").matcher(achievements);
            if (!row.find()) return false;
            name = row.group(1);
        }

        return Pattern.compile("'" + name + "', '\\w+', " + level + ",")
                .matcher(achievements)
                .find();
    }
}
