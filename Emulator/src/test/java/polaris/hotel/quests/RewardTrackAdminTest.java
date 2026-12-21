package polaris.hotel.quests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The staff editor's input rules, without a database. */
class RewardTrackAdminTest {

    private static RewardTrackAdmin.TrackInput track(String id, int startsAt, int endsAt) {
        return new RewardTrackAdmin.TrackInput(id, "blue", 0, startsAt, endsAt, true, 150, 50, 25, 0, true);
    }

    private static RewardTrackAdmin.TaskInput task(String actionType, List<RewardTrack.Level> levels) {
        return new RewardTrackAdmin.TaskInput("season_1", "talk", actionType, "", false, 1, levels);
    }

    private static RewardTrackAdmin.PrizeInput prize(String rewardType, String extra, int productType) {
        return new RewardTrackAdmin.PrizeInput("season_1", "p1", 10, productType, rewardType, extra, 5, false, 1);
    }

    @Test
    void idsAreRequiredShortAndPlain() {
        assertNull(RewardTrackAdmin.validate(track("season_1", 0, 0)));
        assertNull(RewardTrackAdmin.validate(track("Season-2.b", 0, 0)));
        assertNotNull(RewardTrackAdmin.validate(track("", 0, 0)));
        assertNotNull(RewardTrackAdmin.validate(track("has space", 0, 0)));
        assertNotNull(RewardTrackAdmin.validate(track("x".repeat(RewardTrackAdmin.ID_MAX_LENGTH + 1), 0, 0)));
    }

    @Test
    void aTrackWindowMustBeOrdered() {
        assertNull(RewardTrackAdmin.validate(track("s", 100, 200)));
        assertNull(RewardTrackAdmin.validate(track("s", 100, 0)), "an open end is fine");
        assertNotNull(RewardTrackAdmin.validate(track("s", 200, 100)));
        assertNotNull(RewardTrackAdmin.validate(track("s", -1, 0)));
    }

    @Test
    void aTaskNeedsAKnownActionAndGrowingLevels() {
        List<RewardTrack.Level> levels =
                List.of(new RewardTrack.Level(2, 10, false), new RewardTrack.Level(4, 20, false));
        assertNull(RewardTrackAdmin.validate(task("chat_with_someone", levels)));
        assertNull(RewardTrackAdmin.validate(task("TALK_IN_ROOM", levels)), "the enum name is accepted too");
        assertNotNull(RewardTrackAdmin.validate(task("juggle", levels)));
        assertNotNull(RewardTrackAdmin.validate(task("chat_with_someone", List.of())));
        assertNotNull(RewardTrackAdmin.validate(task(
                "chat_with_someone",
                List.of(new RewardTrack.Level(4, 10, false), new RewardTrack.Level(2, 20, false)))));
        assertNotNull(
                RewardTrackAdmin.validate(task("chat_with_someone", List.of(new RewardTrack.Level(0, 10, false)))));
    }

    @Test
    void aTaskWithAnUnknownActionIsSkippedByTheHotelButShownToTheEditor() {
        RewardTrack.Task unknown = new RewardTrack.Task("old", "removed_action", "", false, 1);
        RewardTrack.Task known = new RewardTrack.Task("talk", "chat_with_someone", "", false, 2);

        assertNull(unknown.getGoalType());
        assertFalse(RewardTrackManager.keepsTask(unknown, true), "the hotel could never move it");
        assertTrue(RewardTrackManager.keepsTask(unknown, false), "the editor lists it so it can be fixed");
        assertTrue(RewardTrackManager.keepsTask(known, true));
    }

    @Test
    void aTaskWithMoreLevelsThanAllowedIsRefusedNotCut() {
        assertEquals(0, RewardTrackAdmin.levelsToRead(-3));
        assertEquals(50, RewardTrackAdmin.levelsToRead(50));
        assertEquals(51, RewardTrackAdmin.levelsToRead(51));
        assertEquals(51, RewardTrackAdmin.levelsToRead(Integer.MAX_VALUE), "a huge count reads one past the limit");

        List<RewardTrack.Level> levels = new java.util.ArrayList<>();
        for (int i = 1; i <= RewardTrackAdmin.levelsToRead(60); i++) {
            levels.add(new RewardTrack.Level(i, 1, false));
        }
        assertEquals(
                "A task can have up to 50 levels",
                RewardTrackAdmin.validate(
                        new RewardTrackAdmin.TaskInput("season_1", "talk", "chat_with_someone", "", false, 1, levels)));
        assertNull(RewardTrackAdmin.validate(new RewardTrackAdmin.TaskInput(
                "season_1", "talk", "chat_with_someone", "", false, 1, levels.subList(0, 50))));
    }

    @Test
    void aCurrencyPrizeHandsOutSomethingAndABoostNeverLowersPoints() {
        assertNotNull(RewardTrackAdmin.validate(
                new RewardTrackAdmin.PrizeInput("season_1", "p1", 10, 0, "duckets", "", 0, false, 1)));
        assertNull(RewardTrackAdmin.validate(
                new RewardTrackAdmin.PrizeInput("season_1", "p1", 10, 0, "duckets", "", 1, false, 1)));
        assertNotNull(RewardTrackAdmin.validate(
                new RewardTrackAdmin.TrackInput("s", "blue", 0, 0, 0, true, 50, 0, 0, 0, true)));
        assertNull(RewardTrackAdmin.validate(
                new RewardTrackAdmin.TrackInput("s", "blue", 0, 0, 0, true, 0, 0, 0, 0, true)));
        assertNull(
                RewardTrackAdmin.validate(
                        new RewardTrackAdmin.TrackInput("s", "blue", 0, 0, 0, false, 50, 0, 0, 0, true)),
                "no premium, no boost check");
    }

    @Test
    void aNewOrRetargetedTaskStartsEveryoneAtZero() {
        List<RewardTrack.Level> levels = List.of(new RewardTrack.Level(5, 10, false));
        RewardTrackAdmin.TaskInput respect = task("give_respect", levels);
        assertTrue(RewardTrackAdmin.startsTaskFresh(null, null, respect), "a new id drops leftover rows");
        assertTrue(RewardTrackAdmin.startsTaskFresh("chat_with_someone", "", respect), "another action");
        assertTrue(
                RewardTrackAdmin.startsTaskFresh(
                        "give_respect",
                        "",
                        new RewardTrackAdmin.TaskInput("season_1", "talk", "give_respect", "x", false, 1, levels)),
                "another parameter");
        assertFalse(RewardTrackAdmin.startsTaskFresh("give_respect", "", respect), "new levels keep the progress");
        assertFalse(RewardTrackAdmin.startsTaskFresh("GIVE_RESPECT", null, respect));
    }

    @Test
    void aPrizeNeedsAKnownRewardTypeAndABadgeNeedsItsCode() {
        assertNull(RewardTrackAdmin.validate(prize("duckets", "", 0)));
        assertNull(RewardTrackAdmin.validate(prize(" Diamonds ", "", 0)), "case and spaces are forgiven");
        assertNull(RewardTrackAdmin.validate(prize("badge", "ACH_1", 0)));
        assertNotNull(RewardTrackAdmin.validate(prize("badge", "", 0)));
        assertNotNull(RewardTrackAdmin.validate(prize("gold", "", 0)));
        assertNull(RewardTrackAdmin.validate(prize("furni", "club_sofa", 0)));
        assertNotNull(RewardTrackAdmin.validate(prize("furni", "", 0)), "a furni prize names its item");
        assertNotNull(
                RewardTrackAdmin.validate(
                        new RewardTrackAdmin.PrizeInput("season_1", "p1", 10, 0, "furni", "club_sofa", 99, false, 1)),
                "the copies are capped");
        assertNotNull(RewardTrackAdmin.validate(prize("duckets", "", Short.MAX_VALUE + 1)), "the wire uses a short");
    }

    @Test
    void deletesNameAKnownEntity() {
        assertNull(RewardTrackAdmin.validateDelete("track", "season_1", ""));
        assertNull(RewardTrackAdmin.validateDelete("task", "season_1", "talk"));
        assertNull(RewardTrackAdmin.validateDelete("prize", "season_1", "p1"));
        assertNotNull(RewardTrackAdmin.validateDelete("task", "season_1", ""));
        assertNotNull(RewardTrackAdmin.validateDelete("level", "season_1", "x"));
    }

    @Test
    void textsNeedPlainKeysAndBoundedValues() {
        assertNull(RewardTrackAdmin.validateTexts(
                "season_1", java.util.Map.of("name", "Season 1", "task.talk.desc", "Chat")));
        assertNotNull(RewardTrackAdmin.validateTexts("season_1", java.util.Map.of("has space", "x")));
        assertNotNull(RewardTrackAdmin.validateTexts(
                "season_1", java.util.Map.of("name", "x".repeat(RewardTrackAdmin.TEXT_VALUE_MAX_LENGTH + 1))));
        assertNotNull(RewardTrackAdmin.validateTexts("", java.util.Map.of("name", "x")));
    }

    @Test
    void theChoicesFollowTheServer() {
        assertEquals(
                QuestGoalType.values().length, RewardTrackAdmin.actionTypes().size());
        assertTrue(RewardTrackAdmin.actionTypes().contains("chat_with_someone"));
        assertTrue(RewardTrackAdmin.rewardTypes().contains(QuestRewards.TYPE_BADGE));
    }
}
