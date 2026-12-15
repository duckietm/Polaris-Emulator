package polaris.hotel.campaign.calendar;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CalendarCampaignAccessTest {

    @Test
    void playersOnlyOpenTheDefaultCampaignWhileTheCalendarIsOn() {
        assertTrue(CalendarManager.mayOpenCampaign(true, "advent", "advent", false));
        assertFalse(CalendarManager.mayOpenCampaign(true, "advent", "staff_only", false));
        assertFalse(CalendarManager.mayOpenCampaign(false, "advent", "advent", false));
    }

    @Test
    void staffOpenAnyCampaignButNotWhileTheCalendarIsOff() {
        assertTrue(CalendarManager.mayOpenCampaign(true, "advent", "staff_only", true));
        assertFalse(CalendarManager.mayOpenCampaign(false, "advent", "staff_only", true));
    }
}
