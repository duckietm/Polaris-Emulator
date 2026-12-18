package polaris.architecture;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * A transaction that rolls back in a {@code catch (SQLException e)} misses unchecked exceptions (the economy ledger
 * throws them): the finally then restores auto-commit on the open transaction, which commits half of it. Every catch
 * that rolls back must also catch RuntimeException.
 */
class RollbackCatchesUncheckedContractTest {

    private static final Pattern SQL_ONLY_CATCH = Pattern.compile("catch \\(SQLException \\w+\\) \\{");

    @Test
    void noCatchOfOnlySqlExceptionRollsBack() throws IOException {
        List<String> offenders = new ArrayList<>();

        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String source = Files.readString(file);
                Matcher catches = SQL_ONLY_CATCH.matcher(source);

                while (catches.find()) {
                    String body = body(source, catches.end());

                    if (body.contains(".rollback(")) offenders.add(file + " at offset " + catches.start());
                }
            }
        }

        assertTrue(offenders.isEmpty(), "catch (SQLException) that rolls back: " + offenders);
    }

    /** The text of the block that starts just after its opening brace, nested blocks included. */
    private static String body(String source, int from) {
        int depth = 1;
        int index = from;

        while (index < source.length() && depth > 0) {
            char current = source.charAt(index++);

            if (current == '{') depth++;
            else if (current == '}') depth--;
        }

        return source.substring(from, index);
    }
}
