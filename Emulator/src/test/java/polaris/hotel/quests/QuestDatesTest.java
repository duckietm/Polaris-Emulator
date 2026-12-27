package polaris.hotel.quests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.quests.QuestExpiredComposer;
import polaris.messages.outgoing.quests.QuestsComposer;

/** Quests with a start and an end date: the days of a seasonal calendar open one by one and close again. */
class QuestDatesTest {
    private static final int HOUR = 3600;
    private static final int DAY = 24 * HOUR;

    private final int now = (int) Instant.now().getEpochSecond();
    private final QuestManager manager = new QuestManager(false) {};
    private final User user = mock(User.class);

    @BeforeEach
    void aPlayerOnline() {
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(7);
        when(this.user.getUserInfo()).thenReturn(info);
        when(this.user.getClient()).thenReturn(mock(GameClient.class));
    }

    private void quest(int id, String campaign, int order, boolean daily, int seasonal, int startsAt, int endsAt) {
        this.manager.register(new Quest(
                id,
                campaign,
                "quest_" + id,
                "",
                order,
                QuestGoalType.TALK_IN_ROOM,
                "",
                1,
                Quest.REWARD_DUCKETS,
                5,
                "",
                true,
                daily,
                seasonal,
                0,
                "",
                "1",
                startsAt,
                endsAt));
    }

    private MessageComposer lastSent() {
        ArgumentCaptor<MessageComposer> captor = ArgumentCaptor.forClass(MessageComposer.class);
        verify(this.user.getClient(), atLeast(1)).sendResponse(captor.capture());
        return captor.getValue();
    }

    @Test
    void theCalendarShowsOnlyTheDaysThatAreOpen() {
        this.quest(1, "xmas_1", 1, false, DAY, this.now - 2 * DAY, this.now - DAY);
        this.quest(2, "xmas_2", 2, false, DAY, this.now - HOUR, this.now + HOUR);
        this.quest(3, "xmas_3", 3, false, DAY, this.now + HOUR, this.now + DAY);

        List<QuestsComposer.Quest> days = this.manager.seasonalEntries(this.user);

        assertEquals(1, days.size(), "yesterday is missed and tomorrow is not known yet");
        assertEquals(2, days.getFirst().getId());
        int left = days.getFirst().getSecondsLeft();
        assertTrue(left > HOUR - 60 && left <= HOUR, "it counts down to its end date");
        assertFalse(this.manager.accept(this.user, 1), "a day that is over cannot be started");
        assertFalse(this.manager.accept(this.user, 3), "nor one still to come");
        assertTrue(this.manager.accept(this.user, 2));
    }

    @Test
    void aFinishedDayStaysOnTheCalendarAfterItsEnd() {
        this.quest(1, "xmas_1", 1, false, DAY, this.now - 2 * DAY, this.now - DAY);
        this.manager.stateFor(this.user).put(new UserQuestProgress(1, 1, false, this.now - DAY, this.now - DAY));

        QuestsComposer.Quest day = this.manager.seasonalEntries(this.user).getFirst();

        assertEquals(0, day.getId());
        assertEquals(1, day.getSortOrder());
    }

    @Test
    void aFollowedQuestExpiresAtItsEndAndPaysNothing() {
        this.quest(1, "xmas_1", 1, false, DAY, this.now - 2 * DAY, this.now - 1);
        this.manager.stateFor(this.user).put(new UserQuestProgress(1, 0, true, this.now - DAY, 0));

        this.manager.progress(this.user, QuestGoalType.TALK_IN_ROOM, 1);

        assertTrue(((QuestExpiredComposer) this.lastSent()).isExpired());
        assertNull(this.manager.stateFor(this.user).accepted());
        assertFalse(this.manager.stateFor(this.user).isCompleted(1));
        verify(this.user, never()).givePoints(anyInt(), anyInt(), anyString());
    }

    @Test
    void aQuestThatExpiredWhileThePlayerWasAwayIsToldAtLogin() {
        this.quest(1, "xmas_1", 1, false, DAY, 0, this.now - 1);
        this.manager.stateFor(this.user).put(new UserQuestProgress(1, 0, true, this.now - DAY, 0));

        this.manager.sendTrackedQuest(this.user);
        this.manager.sendTrackedQuest(this.user);

        assertTrue(((QuestExpiredComposer) this.lastSent()).isExpired());
        verify(this.user.getClient()).sendResponse(any(QuestExpiredComposer.class));
    }

    @Test
    void aCampaignSkipsAMissedQuestAndWaitsForTheNextOne() {
        this.quest(1, "event", 1, false, 0, 0, this.now - 1);
        this.quest(2, "event", 2, false, 0, 0, this.now + HOUR);
        assertEquals(2, this.manager.campaignEntries(this.user).getFirst().getId());

        this.quest(3, "later", 1, false, 0, this.now + HOUR, 0);
        assertEquals(1, this.manager.campaignEntries(this.user).size(), "a campaign to come is not in the list");
        assertFalse(this.manager.startCampaign(this.user, "later"));
    }

    @Test
    void aDailyQuestIsOnlyOfferedBetweenItsDates() {
        this.quest(1, "daily", 1, true, 0, 0, this.now - 1);
        this.quest(2, "daily", 2, true, 0, 0, 0);

        assertEquals(2, this.manager.dailyQuest(this.user, true, 0).getQuest().getId());
        assertEquals(1, this.manager.dailyQuest(this.user, true, 0).getEasyQuestCount());
        assertFalse(this.manager.accept(this.user, 1));
    }
}
