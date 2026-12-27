package polaris.core;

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

/** A text asked for without a fallback is an empty message when no migration defines it. */
class ServerTextsContractTest {
    private static final Pattern LOOKUP = Pattern.compile("getTexts\\(\\)\\s*\\.getValue\\(\\s*\"([^\"]+)\"\\s*\\)");

    @Test
    void everyTextAskedForWithoutAFallbackIsDefined() throws Exception {
        String texts = textMigrations();
        Set<String> missing = new TreeSet<>();

        for (Path source : files(Path.of("src/main/java"), ".java")) {
            Matcher lookup = LOOKUP.matcher(Files.readString(source));
            while (lookup.find()) {
                if (!texts.contains("'" + lookup.group(1) + "'")) missing.add(lookup.group(1));
            }
        }

        assertEquals(Set.of(), missing);
    }

    @Test
    void theCurrenciesTheCommandsNameAndTheTourStepsAreDefined() throws Exception {
        String sql =
                Files.readString(Path.of("src/main/resources/db/migration/V20261226133000__missing_server_texts.sql"));

        assertTrue(sql.contains("'seasonal.name.5'"));
        assertTrue(sql.contains("'seasonal.name.1001'"));
        for (int step = 1; step <= 11; step++) {
            assertTrue(sql.contains("'nux.step." + step + "'"), "step " + step);
        }
        assertTrue(sql.contains("ON DUPLICATE KEY UPDATE `value` = `value`"), "a hotel's own wording stays");
    }

    private static String textMigrations() throws IOException {
        StringBuilder sql = new StringBuilder();
        for (Path migration : files(Path.of("src/main/resources/db/migration"), ".sql")) {
            String text = Files.readString(migration);
            if (text.contains("INTO `emulator_texts`")) sql.append(text);
        }
        return sql.toString();
    }

    private static List<Path> files(Path root, String extension) throws IOException {
        try (Stream<Path> paths = Files.walk(root)) {
            return paths.filter(path -> path.toString().endsWith(extension)).toList();
        }
    }
}
