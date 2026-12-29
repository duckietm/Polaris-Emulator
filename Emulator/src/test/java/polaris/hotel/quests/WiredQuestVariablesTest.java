package polaris.hotel.quests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.items.interactions.wired.extra.WiredExtraDailyTask;
import polaris.hotel.items.interactions.wired.extra.WiredExtraQuest;
import polaris.hotel.items.interactions.wired.extra.WiredExtraQuestBase;
import polaris.hotel.items.interactions.wired.extra.WiredExtraQuestChain;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserInventory;
import polaris.hotel.users.UserStats;
import polaris.hotel.users.inventory.BadgesComponent;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.quests.DailyTaskUpdatedComposer;
import polaris.messages.outgoing.quests.QuestCompletedComposer;

/** The quest, quest chain and daily task variables read and move the hotel's real quests and daily tasks. */
class WiredQuestVariablesTest {
    private static final int ROOM_ID = 44;
    private static final int USER_ID = 7;

    private static Quest quest(
            int id, String campaign, String code, String chain, int order, QuestGoalType goal, String data, int count) {
        return new Quest(
                id,
                campaign,
                code,
                chain,
                order,
                goal,
                data,
                count,
                Quest.REWARD_DUCKETS,
                10,
                "",
                true,
                false,
                0,
                0,
                "",
                "1");
    }

    private static QuestManager quests() {
        QuestManager manager = new QuestManager(false) {};
        manager.register(quest(1, "labs", "lever", "labs_chain", 1, QuestGoalType.WIRED, "44", 3));
        manager.register(quest(2, "labs", "tiles", "labs_chain", 2, QuestGoalType.WIRED, "*", 1));
        manager.register(quest(3, "chat", "talk", "", 1, QuestGoalType.TALK_IN_ROOM, "", 2));
        manager.register(quest(4, "other", "lever", "", 1, QuestGoalType.WIRED, "44", 1));
        manager.register(quest(5, "away", "elsewhere", "", 1, QuestGoalType.WIRED, "99", 1));
        return manager;
    }

    private static DailyTaskManager dailyTasks() {
        DailyTaskManager manager = new DailyTaskManager(false) {};
        manager.register(new DailyTask(21, "jump", QuestGoalType.WIRED, "44", 3, false, "duckets", "", 15, "", "1", 1));
        manager.register(
                new DailyTask(22, "talk", QuestGoalType.TALK_IN_ROOM, "", 2, false, "duckets", "", 5, "", "1", 2));
        return manager;
    }

    private static User user() {
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(USER_ID);
        when(info.getUsername()).thenReturn("tester");
        when(info.getCurrencyAmount(anyInt())).thenReturn(100);
        when(user.getUserInfo()).thenReturn(info);
        when(user.getUserStats()).thenReturn(mock(UserStats.class));
        UserInventory inventory = mock(UserInventory.class);
        BadgesComponent badges = mock(BadgesComponent.class);
        when(badges.hasBadge(anyString())).thenReturn(true);
        when(inventory.getBadgesComponent()).thenReturn(badges);
        when(user.getInventory()).thenReturn(inventory);
        when(user.getClient()).thenReturn(mock(GameClient.class));
        return user;
    }

    private static Room room(User user) {
        Room room = mock(Room.class);
        when(room.getId()).thenReturn(ROOM_ID);
        when(room.getUser(USER_ID)).thenReturn(user);
        return room;
    }

    private static <T extends WiredExtraQuestBase> T saved(T box, String text) {
        box.saveData(new WiredSettings(new int[0], text, new int[0], 0), null);
        return box;
    }

    private static WiredExtraQuest questBox(String text) {
        return saved(new WiredExtraQuest(101, 1, mock(Item.class), "", 0, 0), text);
    }

    private static WiredExtraQuestChain chainBox(String text) {
        return saved(new WiredExtraQuestChain(102, 1, mock(Item.class), "", 0, 0), text);
    }

    private static WiredExtraDailyTask dailyBox(String text) {
        return saved(new WiredExtraDailyTask(103, 1, mock(Item.class), "", 0, 0), text);
    }

    private static List<MessageComposer> sent(User user) {
        ArgumentCaptor<MessageComposer> captor = ArgumentCaptor.forClass(MessageComposer.class);
        verify(user.getClient(), org.mockito.Mockito.atLeast(0)).sendResponse(captor.capture());
        return new ArrayList<>(captor.getAllValues());
    }

    @Test
    void codesResolveByCampaignKeyOrAUniqueCode() {
        QuestManager quests = quests();

        assertEquals(1, WiredQuestVariables.resolveQuest(quests, "labs.lever").getId());
        assertEquals(4, WiredQuestVariables.resolveQuest(quests, "other.lever").getId());
        assertNull(WiredQuestVariables.resolveQuest(quests, "lever"), "two campaigns use the code");
        assertEquals(2, WiredQuestVariables.resolveQuest(quests, "tiles").getId());
        assertNull(WiredQuestVariables.resolveQuest(quests, "nothing"));

        assertEquals(
                List.of(1, 2),
                WiredQuestVariables.resolveChain(quests, "labs_chain").stream()
                        .map(Quest::getId)
                        .toList());
        assertEquals(
                List.of(3),
                WiredQuestVariables.resolveChain(quests, "chat").stream()
                        .map(Quest::getId)
                        .toList(),
                "a campaign is a chain too");

        DailyTaskManager tasks = dailyTasks();
        assertEquals(21, WiredQuestVariables.resolveTask(tasks, "jump").getId());
        assertEquals(22, WiredQuestVariables.resolveTask(tasks, "22").getId());
        assertNull(WiredQuestVariables.resolveTask(tasks, "23"));
    }

    @Test
    void onlyWiredGoalsInTheirRoomsAreWritable() {
        assertTrue(WiredQuestVariables.wiredMayWrite(QuestGoalType.WIRED, "12, 44", ROOM_ID));
        assertTrue(WiredQuestVariables.wiredMayWrite(QuestGoalType.WIRED, "*", ROOM_ID));
        assertFalse(WiredQuestVariables.wiredMayWrite(QuestGoalType.WIRED, "", ROOM_ID));
        assertFalse(WiredQuestVariables.wiredMayWrite(QuestGoalType.WIRED, "440", ROOM_ID));
        assertFalse(WiredQuestVariables.wiredMayWrite(QuestGoalType.TALK_IN_ROOM, "*", ROOM_ID));
    }

    @Test
    void aBoxWithoutNameOrCodeKeepsItsOlderUse() {
        assertFalse(WiredQuestVariables.isLinked(questBox("labs.lever")), "no name");
        assertFalse(WiredQuestVariables.isLinked(questBox("laps\t")), "no code");
        assertTrue(WiredQuestVariables.isLinked(questBox("laps\tlabs.lever")));
        assertNull(WiredQuestVariables.definitionInfo(questBox("labs.lever")));

        var info = WiredQuestVariables.definitionInfo(chainBox("labs\tlabs_chain"));
        assertNotNull(info);
        assertEquals("labs", info.getName());
        assertTrue(info.hasValue());
        assertFalse(info.isReadOnly());
    }

    @Test
    void theQuestVariableIsTheUsersRealProgressAndCompletesTheQuest() {
        var managers = new WiredQuestVariables.Managers(quests(), dailyTasks());
        User user = user();
        Room room = room(user);
        WiredExtraQuest box = questBox("lever\tlabs.lever");

        assertNull(WiredQuestVariables.value(managers, room, box, USER_ID), "not started");
        assertNull(WiredQuestVariables.value(managers, room, box, 8), "not in the room");

        assertTrue(WiredQuestVariables.give(managers, room, box, USER_ID, 1, false));
        assertEquals(1, WiredQuestVariables.value(managers, room, box, USER_ID));
        assertEquals(1, managers.quests().stateFor(USER_ID).accepted().getQuestId(), "the quest is tracked");
        assertFalse(WiredQuestVariables.give(managers, room, box, USER_ID, 2, false), "held already");

        // Progress made outside wired shows in the variable.
        managers.quests().stateFor(USER_ID).get(1).setProgress(2);
        assertEquals(2, WiredQuestVariables.value(managers, room, box, USER_ID));

        assertTrue(WiredQuestVariables.update(managers, room, box, USER_ID, 50));
        assertEquals(3, WiredQuestVariables.value(managers, room, box, USER_ID), "capped at the goal");
        assertTrue(managers.quests().stateFor(USER_ID).isCompleted(1));
        verify(user).givePoints(eq(Quest.REWARD_DUCKETS), eq(10), anyString(), anyString(), anyInt());
        assertTrue(sent(user).stream().anyMatch(QuestCompletedComposer.class::isInstance));

        assertFalse(WiredQuestVariables.update(managers, room, box, USER_ID, 0), "a completed quest stays completed");
        assertEquals(3, WiredQuestVariables.value(managers, room, box, USER_ID));
    }

    @Test
    void aQuestThatIsNotWiredOrNotForThisRoomOnlyReads() {
        var managers = new WiredQuestVariables.Managers(quests(), dailyTasks());
        User user = user();
        Room room = room(user);

        WiredExtraQuest chat = questBox("chat\tchat.talk");
        assertFalse(WiredQuestVariables.give(managers, room, chat, USER_ID, 2, true));
        managers.quests().accept(user, 3);
        assertEquals(0, WiredQuestVariables.value(managers, room, chat, USER_ID), "started by the user, readable");
        assertFalse(WiredQuestVariables.update(managers, room, chat, USER_ID, 2));
        assertEquals(0, managers.quests().stateFor(USER_ID).get(3).getProgress());

        assertFalse(WiredQuestVariables.give(managers, room, questBox("away\televsewhere"), USER_ID, 1, true));
        assertFalse(WiredQuestVariables.give(managers, room, questBox("away\taway.elsewhere"), USER_ID, 1, true));
        verify(user, never()).givePoints(anyInt(), anyInt(), anyString());
    }

    @Test
    void theChainCountsCompletedStepsAndAdvancesThroughTheQuestManager() {
        var managers = new WiredQuestVariables.Managers(quests(), dailyTasks());
        User user = user();
        Room room = room(user);
        WiredExtraQuestChain chain = chainBox("labs\tlabs_chain");
        WiredExtraQuest lever = questBox("lever\tlabs.lever");

        assertNull(WiredQuestVariables.value(managers, room, chain, USER_ID));
        assertTrue(WiredQuestVariables.give(managers, room, chain, USER_ID, null, false), "starts the first step");
        assertEquals(0, WiredQuestVariables.value(managers, room, chain, USER_ID));
        assertFalse(WiredQuestVariables.update(managers, room, chain, USER_ID, 2), "the chain's value only reads");

        assertTrue(WiredQuestVariables.update(managers, room, lever, USER_ID, 3));
        assertEquals(1, WiredQuestVariables.value(managers, room, chain, USER_ID));

        assertTrue(WiredQuestVariables.give(managers, room, chain, USER_ID, null, true), "starts the next step");
        assertEquals(2, managers.quests().stateFor(USER_ID).accepted().getQuestId());
        assertFalse(WiredQuestVariables.give(managers, room, chain, USER_ID, null, true), "already on it");
    }

    @Test
    void theDailyTaskVariableIsTodaysRepeats() {
        var managers = new WiredQuestVariables.Managers(quests(), dailyTasks());
        User user = user();
        Room room = room(user);
        WiredExtraDailyTask jump = dailyBox("jumps\tjump");

        assertEquals(0, WiredQuestVariables.value(managers, room, jump, USER_ID), "offered to everyone");
        assertTrue(WiredQuestVariables.has(managers, room, jump, USER_ID));

        assertTrue(WiredQuestVariables.update(managers, room, jump, USER_ID, 2));
        assertEquals(2, WiredQuestVariables.value(managers, room, jump, USER_ID));
        assertTrue(WiredQuestVariables.update(managers, room, jump, USER_ID, 9));
        assertEquals(3, WiredQuestVariables.value(managers, room, jump, USER_ID));
        UserDailyTaskState state = managers.dailyTasks().stateFor(USER_ID).get(21);
        assertTrue(state.isClaimable(), "completed, the user claims the reward");
        DailyTaskUpdatedComposer last = (DailyTaskUpdatedComposer) sent(user).getLast();
        assertNotNull(last);

        assertFalse(WiredQuestVariables.update(managers, room, jump, USER_ID, 0), "a completed task stays completed");
        assertTrue(managers.dailyTasks().claim(user, 21));
        assertEquals(3, WiredQuestVariables.value(managers, room, jump, USER_ID));

        WiredExtraDailyTask talk = dailyBox("talks\t22");
        assertFalse(WiredQuestVariables.update(managers, room, talk, USER_ID, 2), "not a wired task");
        managers.dailyTasks().progress(user, QuestGoalType.TALK_IN_ROOM, 1);
        assertEquals(1, WiredQuestVariables.value(managers, room, talk, USER_ID));
    }

    @Test
    void withoutManagersNothingIsHeld() {
        var managers = new WiredQuestVariables.Managers(null, null);
        User user = user();
        Room room = room(user);

        assertNull(WiredQuestVariables.value(managers, room, questBox("lever\tlabs.lever"), USER_ID));
        assertNull(WiredQuestVariables.value(managers, room, dailyBox("jumps\tjump"), USER_ID));
        assertFalse(WiredQuestVariables.give(managers, room, chainBox("labs\tlabs_chain"), USER_ID, 1, true));
        assertSame(WiredQuestVariables.Kind.CHAIN, WiredQuestVariables.kindOf(chainBox("labs\tlabs_chain")));
    }
}
