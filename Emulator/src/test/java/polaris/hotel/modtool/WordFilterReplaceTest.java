package polaris.hotel.modtool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class WordFilterReplaceTest {
    @Test
    void aFilteredWordIsReplacedWhateverItsCase() {
        assertEquals("a bobba and bobba", WordFilter.replaceIgnoringCase("a BadWord and badword", "badword", "bobba"));
    }

    @Test
    void wordAndReplacementAreTakenLiterally() {
        assertEquals("x $1 y", WordFilter.replaceIgnoringCase("x a.b y", "a.b", "$1"));
        assertEquals("x acb y", WordFilter.replaceIgnoringCase("x acb y", "a.b", "$1"));
    }

    @Test
    void anEmptyKeyChangesNothing() {
        assertEquals("text", WordFilter.replaceIgnoringCase("text", "", "x"));
    }
}
