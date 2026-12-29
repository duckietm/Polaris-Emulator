package polaris.hotel.quests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.campaign.CampaignSchedule;
import polaris.hotel.campaign.CampaignSchedule.Campaign;
import polaris.hotel.campaign.CampaignSchedule.Window;

class CampaignWindowTest {
    private static CampaignSchedule xmas(boolean enabled) {
        return CampaignSchedule.of(List.of(new Campaign("xmas", enabled, new Window(100, 200))));
    }

    private static Quest quest(String campaign, int seasonalSeconds) {
        return new Quest(
                1,
                campaign,
                "q",
                "c",
                3,
                QuestGoalType.WAVE,
                "g",
                2,
                5,
                7,
                "B",
                true,
                false,
                seasonalSeconds,
                0,
                "p",
                "2");
    }

    @Test
    void aQuestAndATrackOfOneCampaignRunTogether() {
        Quest quest = quest("xmas", 0).scheduledBy(xmas(true));
        RewardTrack track = new RewardTrack("snow", "blue", 1, 0, 0, true, 1.5, 25, 5, 10);
        track.setCreatedMs(9);
        track.setCampaignCode("xmas");
        track.addPrize(new RewardTrack.Prize("p", 10, 4, "badge", "X", 1, false, 1));
        track.addTask(new RewardTrack.Task("t", "wave", "", false, 1));
        RewardTrack scheduled = track.scheduledBy(xmas(true));

        for (int now : new int[] {99, 100, 199, 200}) {
            boolean open = now >= 100 && now < 200;
            assertEquals(open, quest.isOpen(now), "quest at " + now);
            assertEquals(open, scheduled.isActive(now), "track at " + now);
        }
        assertEquals(7, quest.getRewardAmount());
        assertEquals("B", quest.getRewardBadge());
        assertEquals(3, quest.getSortOrder());
        assertEquals(9, scheduled.getCreatedMs());
        assertEquals(1, scheduled.getPrizes().size());
        assertEquals(1, scheduled.getTasks().size());
        assertEquals(10, scheduled.getPremiumCostCredits());
        assertEquals(0, track.getStartsAt(), "the staff editor keeps the track's own dates");
    }

    @Test
    void switchedOffHidesBothAndOtherCampaignsAreLeftAlone() {
        assertNull(quest("xmas", 0).scheduledBy(xmas(false)));
        Quest other = quest("chat", 0);
        assertSame(other, other.scheduledBy(xmas(false)));
        RewardTrack track = new RewardTrack("snow", "blue", 1, 0, 0, false, 0, 0, 0, 0);
        assertSame(track, track.scheduledBy(xmas(false)));
        track.setCampaignCode("xmas");
        assertNull(track.scheduledBy(xmas(false)));
    }

    @Test
    void theDaysOfTheSeasonalCalendarFollowTheirCampaign() {
        assertEquals(100, quest("xmas_24", 60).scheduledBy(xmas(true)).getStartsAt());
        assertEquals(0, quest("xmas_24", 0).scheduledBy(xmas(true)).getStartsAt());
    }
}
