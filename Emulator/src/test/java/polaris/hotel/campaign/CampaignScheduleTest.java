package polaris.hotel.campaign;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.campaign.CampaignSchedule.Campaign;
import polaris.hotel.campaign.CampaignSchedule.Window;

class CampaignScheduleTest {
    private static CampaignSchedule schedule(String code, boolean enabled, int startsAt, int endsAt) {
        return CampaignSchedule.of(List.of(new Campaign(code, enabled, new Window(startsAt, endsAt))));
    }

    @Test
    void aCampaignWithoutARowKeepsItsOwnDates() {
        assertEquals(new Window(10, 20), CampaignSchedule.NONE.apply("xmas", 10, 20));
        assertEquals(new Window(0, 0), schedule("easter", false, 5, 6).apply("xmas", 0, 0));
        assertEquals(new Window(0, 0), schedule("easter", false, 5, 6).apply(null, 0, 0));
    }

    @Test
    void theRowStartsAndStopsWhatHasNoDatesItself() {
        assertEquals(new Window(100, 200), schedule("xmas", true, 100, 200).apply("XMAS", 0, 0));
        assertEquals(new Window(0, 200), schedule("xmas", true, 0, 200).apply("xmas", 0, 0));
    }

    @Test
    void ownDatesCanOnlyNarrowTheCampaign() {
        CampaignSchedule schedule = schedule("xmas", true, 100, 200);
        assertEquals(new Window(120, 180), schedule.apply("xmas", 120, 180));
        assertEquals(new Window(100, 200), schedule.apply("xmas", 50, 300));
        assertEquals(new Window(120, 0), schedule("xmas", true, 100, 0).apply("xmas", 120, 0));
    }

    @Test
    void aCampaignSwitchedOffRunsNothing() {
        assertNull(schedule("xmas", false, 0, 0).apply("xmas", 0, 0));
    }

    @Test
    void theDaysOfASeasonalCalendarShareOneRowUnlessTheyHaveTheirOwn() {
        assertEquals(new Window(100, 200), schedule("xmas", true, 100, 200).applySeasonal("xmas_24", 0, 0));
        assertEquals(
                new Window(0, 0),
                schedule("xmas", true, 100, 200).apply("xmas_24", 0, 0),
                "only seasonal quests are named by day");
        CampaignSchedule both = CampaignSchedule.of(List.of(
                new Campaign("xmas", true, new Window(100, 200)), new Campaign("xmas_24", true, new Window(150, 160))));
        assertEquals(new Window(150, 160), both.applySeasonal("xmas_24", 0, 0));
    }
}
