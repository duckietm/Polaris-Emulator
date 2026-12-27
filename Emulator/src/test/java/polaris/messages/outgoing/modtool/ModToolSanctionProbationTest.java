package polaris.messages.outgoing.modtool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The probation left was always sent as 0, which the client showed as one day. */
class ModToolSanctionProbationTest {
    @Test
    void countsTheHoursLeftRoundedUp() {
        assertEquals(0, ModToolSanctionInfoComposer.probationHoursLeft(100, 100));
        assertEquals(0, ModToolSanctionInfoComposer.probationHoursLeft(100, 5000));
        assertEquals(1, ModToolSanctionInfoComposer.probationHoursLeft(101, 100));
        assertEquals(48, ModToolSanctionInfoComposer.probationHoursLeft(48 * 3600, 0));
    }
}
