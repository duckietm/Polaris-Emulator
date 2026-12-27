package polaris.database.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** An achievement the emulator progresses by name does nothing when no migration defines it. */
class CountedAchievementsMigrationContractTest {
    private static final Path MIGRATIONS = Path.of("src/main/resources/db/migration");
    private static final Path MIGRATION = MIGRATIONS.resolve("V20261226123000__counted_achievements_without_rows.sql");
    private static final Pattern LOOKUP = Pattern.compile("getAchievement\\(\\s*\"(\\w+)\"");
    private static final Pattern INSERTED = Pattern.compile("WHERE present\\.`name` = '(\\w+)'\\);");

    /** Neither has a badge or a text, so a level would show an empty badge. */
    private static final Set<String> WITHOUT_BADGES = Set.of("GnomeRespectReceiver", "LeprechaunRespectReceiver");

    @Test
    void everyAchievementLookedUpByNameIsDefined() throws Exception {
        String achievements = achievementMigrations();
        Set<String> missing = new TreeSet<>();

        for (Path source : files(Path.of("src/main/java"), ".java")) {
            Matcher lookup = LOOKUP.matcher(Files.readString(source));
            while (lookup.find()) {
                if (!achievements.contains("'" + lookup.group(1) + "'")) missing.add(lookup.group(1));
            }
        }

        assertEquals(new TreeSet<>(WITHOUT_BADGES), missing);
    }

    @Test
    void eachIsAddedOnlyWhereTheHotelHasNone() throws Exception {
        String sql = Files.readString(MIGRATION);
        Matcher inserted = INSERTED.matcher(sql);
        int count = 0;

        while (inserted.find()) {
            String name = inserted.group(1);
            assertTrue(sql.contains("SELECT '" + name + "' AS `name`, 1 AS `level`"), name);
            count++;
        }

        assertEquals(23, count);
        assertEquals(count, sql.split("INSERT INTO `achievements`", -1).length - 1);
    }

    private static String achievementMigrations() throws IOException {
        StringBuilder sql = new StringBuilder();
        for (Path migration : files(MIGRATIONS, ".sql")) {
            String text = Files.readString(migration);
            if (text.contains("INSERT INTO `achievements`")) sql.append(text);
        }
        return sql.toString();
    }

    private static List<Path> files(Path root, String extension) throws IOException {
        try (Stream<Path> paths = Files.walk(root)) {
            return paths.filter(path -> path.toString().endsWith(extension)).toList();
        }
    }
}
