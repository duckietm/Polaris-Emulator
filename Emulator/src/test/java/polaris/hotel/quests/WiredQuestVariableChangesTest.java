package polaris.hotel.quests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredExtra;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.items.interactions.wired.extra.WiredExtraDailyTask;
import polaris.hotel.items.interactions.wired.extra.WiredExtraQuest;
import polaris.hotel.items.interactions.wired.extra.WiredExtraQuestBase;
import polaris.hotel.items.interactions.wired.extra.WiredExtraQuestChain;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomSpecialTypes;
import polaris.hotel.rooms.variables.RoomUserVariableManager;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserInventory;
import polaris.hotel.users.UserStats;
import polaris.hotel.users.inventory.BadgesComponent;

/** Progress made outside wired reaches the linked variables of the user's room, once, and only where there are any. */
class WiredQuestVariableChangesTest {
    private static final int USER_ID = 7;
    private static final int QUEST_BOX = 101;
    private static final int CHAIN_BOX = 102;
    private static final int DAILY_BOX = 103;

    private static <T extends WiredExtraQuestBase> T saved(T box, String text) {
        box.saveData(new WiredSettings(new int[0], text, new int[0], 0), null);
        return box;
    }

    private static List<InteractionWiredExtra> boxes() {
        return List.of(
                saved(new WiredExtraQuest(QUEST_BOX, 1, mock(Item.class), "", 0, 0), "talks\tchat.talk"),
                saved(new WiredExtraQuestChain(CHAIN_BOX, 1, mock(Item.class), "", 0, 0), "chat\tchat"),
                saved(new WiredExtraDailyTask(DAILY_BOX, 1, mock(Item.class), "", 0, 0), "talking\ttalk"));
    }

    private static Room room(User user, RoomUserVariableManager variables, List<InteractionWiredExtra> boxes) {
        Room room = mock(Room.class);
        RoomSpecialTypes special = mock(RoomSpecialTypes.class);
        Set<InteractionWiredExtra> extras = new LinkedHashSet<>(boxes);
        when(room.getId()).thenReturn(44);
        when(room.getUser(USER_ID)).thenReturn(user);
        when(room.getUserVariableManager()).thenReturn(variables);
        when(room.getRoomSpecialTypes()).thenReturn(special);
        when(special.getExtras()).thenReturn(extras);
        when(user.getUserInfo().getCurrentRoom()).thenReturn(room);
        return room;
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

    private static QuestManager quests() {
        QuestManager manager = new QuestManager(false) {};
        manager.register(new Quest(
                1,
                "chat",
                "talk",
                "",
                1,
                QuestGoalType.TALK_IN_ROOM,
                "",
                2,
                Quest.REWARD_DUCKETS,
                10,
                "",
                true,
                false,
                0,
                0,
                "",
                "1"));
        return manager;
    }

    private static DailyTaskManager dailyTasks() {
        DailyTaskManager manager = new DailyTaskManager(false) {};
        manager.register(
                new DailyTask(21, "talk", QuestGoalType.TALK_IN_ROOM, "", 3, false, "duckets", "", 5, "", "1", 1));
        return manager;
    }

    @Test
    void questProgressFromTheEngineReachesTheQuestAndChainVariables() {
        User user = user();
        RoomUserVariableManager variables = mock(RoomUserVariableManager.class);
        room(user, variables, boxes());
        QuestManager quests = quests();

        quests.accept(user, 1);
        verify(variables).linkedVariableChanged(USER_ID, QUEST_BOX, false, null);
        verify(variables).linkedVariableChanged(USER_ID, CHAIN_BOX, false, null);

        quests.progress(user, QuestGoalType.TALK_IN_ROOM, 1);
        verify(variables).linkedVariableChanged(USER_ID, QUEST_BOX, true, 0);
        verify(variables).linkedVariableChanged(USER_ID, CHAIN_BOX, true, 0);

        // The completion: the quest at 1 of 2 and the chain at 0 steps were the values before.
        quests.progress(user, QuestGoalType.TALK_IN_ROOM, 1);
        verify(variables).linkedVariableChanged(USER_ID, QUEST_BOX, true, 1);
        verify(variables, times(2)).linkedVariableChanged(USER_ID, CHAIN_BOX, true, 0);
        verify(variables, never()).linkedVariableChanged(eq(USER_ID), eq(DAILY_BOX), anyBoolean(), isNull());

        // A goal the tracked quest does not count reads nothing.
        quests.progress(user, QuestGoalType.VISIT_ROOMS, 1);
        verify(variables, times(6)).linkedVariableChanged(anyInt(), anyInt(), anyBoolean(), any());
    }

    @Test
    void dailyTaskProgressReachesTheDailyTaskVariable() {
        User user = user();
        RoomUserVariableManager variables = mock(RoomUserVariableManager.class);
        room(user, variables, boxes());
        DailyTaskManager tasks = dailyTasks();

        tasks.progress(user, QuestGoalType.TALK_IN_ROOM, 1);
        tasks.progress(user, QuestGoalType.TALK_IN_ROOM, 1);
        verify(variables).linkedVariableChanged(USER_ID, DAILY_BOX, true, 0);
        verify(variables).linkedVariableChanged(USER_ID, DAILY_BOX, true, 1);
        verify(variables, never()).linkedVariableChanged(eq(USER_ID), eq(QUEST_BOX), anyBoolean(), any());

        tasks.progress(user, QuestGoalType.VISIT_ROOMS, 1);
        verify(variables, times(2)).linkedVariableChanged(anyInt(), anyInt(), anyBoolean(), any());
    }

    @Test
    void theDaysTurnIsHeardWithYesterdaysValue() throws Exception {
        User user = user();
        RoomUserVariableManager variables = mock(RoomUserVariableManager.class);
        room(user, variables, boxes());
        DailyTaskManager tasks = dailyTasks();
        DailyTaskManager.UserDailyTasks yesterday = new DailyTaskManager.UserDailyTasks(USER_ID, "2026-01-01");
        yesterday.put(new UserDailyTaskState(21, "2026-01-01", 2, UserDailyTaskState.STATUS_OPEN));
        DailyTaskManager.UserDailyTasks absent = new DailyTaskManager.UserDailyTasks(8, "2026-01-01");
        Field field = DailyTaskManager.class.getDeclaredField("users");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<Integer, DailyTaskManager.UserDailyTasks> users =
                (Map<Integer, DailyTaskManager.UserDailyTasks>) field.get(tasks);
        users.put(USER_ID, yesterday);
        users.put(8, absent);

        tasks.turnDay(id -> id == USER_ID ? user : null);

        verify(variables).linkedVariableChanged(USER_ID, DAILY_BOX, true, 2);
        assertTrue(users.isEmpty(), "earlier days are dropped; the user who is not online only that");
        assertNotSame(yesterday, tasks.stateFor(USER_ID));
        assertEquals(DailyTaskManager.today(), tasks.stateFor(USER_ID).getDay());
    }

    @Test
    void noRoomOrNoLinkedBoxMeansNoWork() {
        User user = user();
        RoomUserVariableManager variables = mock(RoomUserVariableManager.class);
        Room room = room(
                user,
                variables,
                List.of(saved(
                        new WiredExtraQuest(QUEST_BOX, 1, mock(Item.class), "", 0, 0),
                        "chat.talk"))); // no name: not linked
        QuestManager quests = quests();

        quests.accept(user, 1);
        quests.progress(user, QuestGoalType.TALK_IN_ROOM, 1);
        verifyNoInteractions(variables);

        when(user.getUserInfo().getCurrentRoom()).thenReturn(null);
        quests.progress(user, QuestGoalType.TALK_IN_ROOM, 1);
        verifyNoInteractions(variables);
        assertSame(room.getUserVariableManager(), variables);
    }

    @Test
    void anOuterWatchHearsAnInnerChangeOnce() {
        User user = user();
        RoomUserVariableManager variables = mock(RoomUserVariableManager.class);
        Room room = room(user, variables, boxes());
        QuestManager quests = quests();

        Runnable outer = WiredQuestVariables.watch(
                variables, room, USER_ID, new WiredQuestVariables.Managers(quests, dailyTasks()));
        quests.accept(user, 1);
        verifyNoInteractions(variables);
        outer.run();

        verify(variables).linkedVariableChanged(USER_ID, QUEST_BOX, false, null);
        verify(variables).linkedVariableChanged(USER_ID, CHAIN_BOX, false, null);
        verify(variables).linkedVariableChanged(USER_ID, DAILY_BOX, true, 0);

        // Released: the next change is heard again.
        quests.progress(user, QuestGoalType.TALK_IN_ROOM, 1);
        verify(variables).linkedVariableChanged(USER_ID, QUEST_BOX, true, 0);
    }

    private static Integer any() {
        return org.mockito.ArgumentMatchers.any();
    }
}
