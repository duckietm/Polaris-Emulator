package polaris.hotel.modtool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.database.SqlQueries;

class ModToolEvidenceTest {
    private static ModToolChatLog line(int timestamp, int userId, String text) {
        return new ModToolChatLog(timestamp, userId, "u" + userId, text);
    }

    private static List<Integer> highlighted(List<ModToolChatLog> lines) {
        return lines.stream().filter(l -> l.highlighted).map(l -> l.timestamp).toList();
    }

    @Test
    void thePickedLinesAreHighlightedInTheLog() {
        List<ModToolChatLog> log =
                List.of(line(40, 8, "Hi"), line(30, 9, "Test 1"), line(20, 8, "Test 1"), line(10, 8, "Hi"));

        assertEquals(
                List.of(40, 20),
                highlighted(
                        ModToolEvidence.highlight(log, List.of(line(0, 8, "Test 1"), line(0, 8, "Hi")), text -> text)));
        assertEquals(
                List.of(40, 10),
                highlighted(ModToolEvidence.highlight(log, List.of(line(0, 8, "Hi"), line(0, 8, "Hi")), t -> t)),
                "a text picked twice was said twice");
    }

    @Test
    void aFilteredLineIsFoundByWhatWasShown() {
        List<ModToolChatLog> log = List.of(line(40, 8, "you Test 2"));

        assertEquals(
                List.of(40),
                highlighted(ModToolEvidence.highlight(
                        log, List.of(line(0, 8, "you bobba")), text -> text.replace("Test 2", "bobba"))));
    }

    @Test
    void aMadeUpLineIsNotAdded() {
        List<ModToolChatLog> log = List.of(line(40, 8, "Hi"));
        List<ModToolChatLog> lines = ModToolEvidence.highlight(log, List.of(line(0, 8, "never said")), text -> text);

        assertEquals(1, lines.size());
        assertTrue(highlighted(lines).isEmpty());
        assertEquals(1, ModToolEvidence.highlight(log, null, text -> text).size());
    }

    @Test
    void theChatAroundAReportIsNewestFirst() {
        List<Object[]> parameters = new ArrayList<>();
        ModToolManager manager = mock(ModToolManager.class, CALLS_REAL_METHODS);

        try (MockedStatic<SqlQueries> queries = mockStatic(SqlQueries.class)) {
            queries.when(() -> SqlQueries.query(anyString(), any(), any(Object[].class)))
                    .thenAnswer(call -> {
                        Object[] arguments = call.getArguments();
                        parameters.add(Arrays.copyOfRange(arguments, 2, arguments.length));
                        return call.<String>getArgument(0).contains("> ?")
                                ? List.of(line(101, 8, "a"), line(102, 8, "b"))
                                : List.of(line(100, 8, "c"), line(90, 8, "d"));
                    });

            List<ModToolChatLog> lines = manager.getRoomChatlogAround(50, 100);

            assertEquals(
                    List.of(102, 101, 100, 90),
                    lines.stream().map(l -> l.timestamp).toList());
        }

        assertEquals(List.of(50, 100, ModToolManager.EVIDENCE_LINES_AFTER), List.of(parameters.get(0)));
        assertEquals(List.of(50, 100, ModToolManager.EVIDENCE_LINES_BEFORE), List.of(parameters.get(1)));
    }
}
