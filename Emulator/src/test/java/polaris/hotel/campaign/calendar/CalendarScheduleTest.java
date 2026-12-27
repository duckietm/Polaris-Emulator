package polaris.hotel.campaign.calendar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.core.ConfigurationManager;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.users.User;
import polaris.hotel.users.UserStats;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.events.calendar.AdventCalendarDataComposer;
import polaris.messages.outgoing.events.calendar.AdventCalendarProductComposer;

class CalendarScheduleTest {
    private static final int DAY = 86400;
    private static final int START = 1_000 * DAY;

    private static CalendarCampaign campaign(int start) {
        return new CalendarCampaign(5, "advent", "", start, 24, true);
    }

    private static CalendarRewardClaimed claim(int campaignId, int day) {
        return new CalendarRewardClaimed(1, campaignId, day, 1, new Timestamp(0));
    }

    @Test
    void aCampaignRunsFromItsFirstSecondUntilTheDayAfterItsLastDoor() {
        CalendarCampaign campaign = campaign(START);

        assertFalse(CalendarSchedule.isRunning(campaign, START - 1));
        assertTrue(CalendarSchedule.isRunning(campaign, START));
        assertTrue(CalendarSchedule.isRunning(campaign, START + 24L * DAY));
        assertFalse(CalendarSchedule.isRunning(campaign, START + 25L * DAY));
        assertEquals(-1, CalendarSchedule.daysSinceStart(campaign, START - 1));
        assertEquals(3, CalendarSchedule.daysSinceStart(campaign, START + 4L * DAY - 1));
    }

    @Test
    void onlyTheDoorsOfTheSentCampaignAreTold() {
        assertEquals(
                List.of(2),
                CalendarSchedule.claimsOf(campaign(START), List.of(claim(5, 2), claim(6, 3), claim(4, 1))).stream()
                        .map(CalendarRewardClaimed::getDay)
                        .toList());
    }

    @Test
    void thereIsNoCalendarOutsideTheCampaign() {
        User user = mock(User.class);
        when(user.getUserStats()).thenReturn(mock(UserStats.class));

        assertNull(CalendarSchedule.dataFor(null, user, START));
        assertNull(CalendarSchedule.dataFor(campaign(START), user, START + 25L * DAY));
        assertNull(CalendarSchedule.dataFor(campaign(START), user, START - 1));
    }

    @Test
    void aRefusedDoorIsAnsweredAndTellsWhichDayItIs() throws Exception {
        CalendarCampaign running = campaign((int) Instant.now().getEpochSecond() - DAY);
        List<MessageComposer> answers = refusedDoor(running);

        assertEquals(2, answers.size());
        assertFalse(assertInstanceOf(AdventCalendarProductComposer.class, answers.getFirst())
                .isVisible());
        assertNotNull(answers.getFirst().compose());
        assertInstanceOf(AdventCalendarDataComposer.class, answers.get(1));
    }

    @Test
    void aDoorOfAnEndedCampaignIsOnlyRefused() throws Exception {
        assertEquals(1, refusedDoor(campaign(START)).size());
    }

    private static UserStats statsWithoutClaims() throws ReflectiveOperationException {
        UserStats stats = mock(UserStats.class);
        Field claims = UserStats.class.getField("calendarRewardsClaimed");
        claims.setAccessible(true);
        claims.set(stats, new ArrayList<CalendarRewardClaimed>());
        return stats;
    }

    private static List<MessageComposer> refusedDoor(CalendarCampaign campaign) throws Exception {
        CalendarManager manager = mock(CalendarManager.class, CALLS_REAL_METHODS);
        doReturn(campaign).when(manager).getCalendarCampaign("advent");
        ConfigurationManager config = mock(ConfigurationManager.class);
        when(config.getBoolean("hotel.calendar.enabled")).thenReturn(true);
        when(config.getValue(anyString())).thenReturn("advent");
        GameClient client = mock(GameClient.class);
        User user = mock(User.class);
        UserStats stats = statsWithoutClaims();
        when(user.getClient()).thenReturn(client);
        when(user.getUserStats()).thenReturn(stats);

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getConfig).thenReturn(config);
            manager.claimCalendarReward(user, "advent", 99, false);
        }

        ArgumentCaptor<MessageComposer> sent = ArgumentCaptor.forClass(MessageComposer.class);
        verify(client, atLeast(1)).sendResponse(sent.capture());
        return sent.getAllValues();
    }

    @Test
    void loginAndTheCommandShareTheScheduleAndBothOpenTheWindow() throws Exception {
        for (String path : List.of("hotel/commands/CalendarCommand", "messages/incoming/handshake/UsernameEvent")) {
            String source = Files.readString(Path.of("src/main/java/polaris/" + path + ".java"));

            assertTrue(source.contains("CalendarSchedule.dataFor("), path);
            assertTrue(source.contains("new NuxAlertComposer(\"openView/calendar\")"), path);
        }
    }
}
