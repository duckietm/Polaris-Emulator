package polaris.hotel.rooms.variables;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredExtra;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.items.interactions.wired.extra.WiredExtraDailyTask;
import polaris.hotel.items.interactions.wired.extra.WiredExtraQuest;
import polaris.hotel.items.interactions.wired.extra.WiredExtraQuestBase;
import polaris.hotel.items.interactions.wired.extra.WiredExtraQuestChain;
import polaris.hotel.quests.DailyTask;
import polaris.hotel.quests.DailyTaskManager;
import polaris.hotel.quests.Quest;
import polaris.hotel.quests.QuestGoalType;
import polaris.hotel.quests.QuestManager;
import polaris.hotel.quests.WiredQuestVariables;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomSpecialTypes;
import polaris.hotel.rooms.WiredVariableDefinitionInfo;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserInventory;
import polaris.hotel.users.UserStats;
import polaris.hotel.users.inventory.BadgesComponent;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredManager;

/** The room's user variables list the quest and daily task boxes as variables and move the real quests. */
class RoomUserVariableQuestLinkTest {
    private static final int USER_ID = 7;
    private static final int QUEST_BOX = 101;
    private static final int CHAIN_BOX = 102;
    private static final int DAILY_BOX = 103;
    private static final int LEGACY_BOX = 104;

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

    private static <T extends WiredExtraQuestBase> T saved(T box, String text) {
        box.saveData(new WiredSettings(new int[0], text, new int[0], 0), null);
        return box;
    }

    private static Room room(User user, InteractionWiredExtra... boxes) {
        Room room = mock(Room.class);
        RoomSpecialTypes special = mock(RoomSpecialTypes.class);
        Set<InteractionWiredExtra> extras = new LinkedHashSet<>(List.of(boxes));
        when(room.getId()).thenReturn(44);
        when(room.getWiredTimezone()).thenReturn("UTC");
        when(room.getUser(USER_ID)).thenReturn(user);
        when(room.getCurrentUsers()).thenReturn(new ConcurrentHashMap<>(java.util.Map.of(USER_ID, user)));
        when(room.getRoomSpecialTypes()).thenReturn(special);
        when(special.getExtras()).thenReturn(extras);
        when(special.getExtras(0, 0)).thenReturn(extras);
        for (InteractionWiredExtra box : boxes)
            when(special.getExtra(box.getId())).thenReturn(box);
        return room;
    }

    private static WiredQuestVariables.Managers managers() {
        QuestManager quests = new QuestManager(false) {};
        quests.register(new Quest(
                1,
                "labs",
                "lever",
                "",
                1,
                QuestGoalType.WIRED,
                "44",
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
        DailyTaskManager dailyTasks = new DailyTaskManager(false) {};
        dailyTasks.register(
                new DailyTask(21, "jump", QuestGoalType.WIRED, "*", 3, false, "duckets", "", 5, "", "1", 1));
        return new WiredQuestVariables.Managers(quests, dailyTasks);
    }

    private static RoomUserVariableManager manager(Room room, WiredQuestVariables.Managers managers) {
        return new RoomUserVariableManager(
                room, new RoomUserVariableRepository(mock(DataSource.class)), () -> 1_800_000_000, () -> managers);
    }

    @Test
    void theBoxesAreUserVariablesOfTheirOwn() {
        WiredExtraQuest quest =
                saved(new WiredExtraQuest(QUEST_BOX, 1, mock(Item.class), "", 0, 0), "lever\tlabs.lever");
        WiredExtraDailyTask daily =
                saved(new WiredExtraDailyTask(DAILY_BOX, 1, mock(Item.class), "", 0, 0), "jumps\tjump");
        WiredExtraQuest legacy = saved(new WiredExtraQuest(LEGACY_BOX, 1, mock(Item.class), "", 0, 0), "labs.lever");
        RoomUserVariableManager manager = manager(room(user(), quest, daily, legacy), managers());

        List<String> names = manager.getAllDefinitionInfos().stream()
                .map(WiredVariableDefinitionInfo::getName)
                .toList();
        assertEquals(List.of("jumps", "lever"), names, "no parts, and a box without a name stays an add-on");
        assertNotNull(manager.getDefinitionInfo(QUEST_BOX));
        assertNull(manager.getDefinitionInfo(LEGACY_BOX));
    }

    @Test
    void writesMoveTheRealQuestAndFireVariableChanged() {
        User user = user();
        WiredExtraQuest quest =
                saved(new WiredExtraQuest(QUEST_BOX, 1, mock(Item.class), "", 0, 0), "lever\tlabs.lever");
        WiredQuestVariables.Managers managers = managers();
        Room room = room(user, quest);
        RoomUserVariableManager manager = manager(room, managers);

        assertFalse(manager.hasVariable(USER_ID, QUEST_BOX));
        try (MockedStatic<WiredManager> wired = mockStatic(WiredManager.class)) {
            assertTrue(manager.assignVariable(USER_ID, QUEST_BOX, 1, false));
            wired.verify(() -> WiredManager.triggerUserVariableChanged(
                    eq(room),
                    eq(USER_ID),
                    eq(QUEST_BOX),
                    eq(true),
                    eq(false),
                    org.mockito.ArgumentMatchers.any(),
                    anyLong(),
                    anyLong()));

            assertEquals(1, manager.getCurrentValue(USER_ID, QUEST_BOX));
            assertTrue(manager.updateVariableValue(USER_ID, QUEST_BOX, 2));
            wired.verify(() -> WiredManager.triggerUserVariableChanged(
                    eq(room),
                    eq(USER_ID),
                    eq(QUEST_BOX),
                    eq(false),
                    eq(false),
                    eq(WiredEvent.VariableChangeKind.INCREASED),
                    eq(1L),
                    eq(2L)));
        }

        assertTrue(managers.quests().stateFor(USER_ID).isCompleted(1));
        org.mockito.Mockito.verify(user)
                .givePoints(eq(Quest.REWARD_DUCKETS), eq(10), anyString(), anyString(), anyInt());
        assertFalse(manager.removeVariable(USER_ID, QUEST_BOX), "a started quest cannot be taken back");

        RoomUserVariableManager.AssignmentEntry entry =
                manager.createSnapshot().getUsers().getFirst().getAssignments().stream()
                        .filter(assignment -> assignment.getVariableItemId() == QUEST_BOX)
                        .findFirst()
                        .orElseThrow();
        assertEquals(2, entry.getValue());
    }

    @Test
    void theDailyTaskVariableIsHeldByEveryoneInTheRoom() {
        User user = user();
        WiredExtraDailyTask daily =
                saved(new WiredExtraDailyTask(DAILY_BOX, 1, mock(Item.class), "", 0, 0), "jumps\tjump");
        WiredQuestVariables.Managers managers = managers();
        RoomUserVariableManager manager = manager(room(user, daily), managers);

        assertTrue(manager.hasVariable(USER_ID, DAILY_BOX));
        assertFalse(manager.hasVariable(8, DAILY_BOX), "not in the room");
        try (MockedStatic<WiredManager> _ = mockStatic(WiredManager.class)) {
            assertTrue(manager.updateVariableValue(USER_ID, DAILY_BOX, 3));
        }
        assertEquals(3, manager.getCurrentValue(USER_ID, DAILY_BOX));
        assertTrue(managers.dailyTasks().stateFor(USER_ID).get(21).isClaimable());
    }

    @Test
    void aWiredCompletionIsHeardOnTheChainToo() {
        User user = user();
        WiredExtraQuest quest =
                saved(new WiredExtraQuest(QUEST_BOX, 1, mock(Item.class), "", 0, 0), "lever\tlabs.lever");
        WiredExtraQuestChain chain =
                saved(new WiredExtraQuestChain(CHAIN_BOX, 1, mock(Item.class), "", 0, 0), "labs\tlabs");
        WiredQuestVariables.Managers managers = managers();
        Room room = room(user, quest, chain);
        RoomUserVariableManager manager = manager(room, managers);
        when(user.getUserInfo().getCurrentRoom()).thenReturn(room);
        when(room.getUserVariableManager()).thenReturn(manager);
        try (MockedStatic<WiredManager> wired = mockStatic(WiredManager.class)) {
            assertTrue(manager.assignVariable(USER_ID, QUEST_BOX, 0, false));
            assertTrue(manager.updateVariableValue(USER_ID, QUEST_BOX, 2));
            wired.verify(
                    () -> WiredManager.triggerUserVariableChanged(
                            eq(room),
                            eq(USER_ID),
                            eq(CHAIN_BOX),
                            eq(false),
                            eq(false),
                            eq(WiredEvent.VariableChangeKind.INCREASED),
                            eq(0L),
                            eq(1L)),
                    times(1));
            wired.verify(
                    () -> WiredManager.triggerUserVariableChanged(
                            eq(room),
                            eq(USER_ID),
                            eq(QUEST_BOX),
                            anyBoolean(),
                            anyBoolean(),
                            org.mockito.ArgumentMatchers.any(),
                            anyLong(),
                            anyLong()),
                    times(2));
            wired.verify(
                    () -> WiredManager.triggerUserVariableChanged(
                            eq(room),
                            eq(USER_ID),
                            eq(QUEST_BOX),
                            eq(false),
                            eq(false),
                            eq(WiredEvent.VariableChangeKind.INCREASED),
                            eq(0L),
                            eq(2L)),
                    times(1));

            assertFalse(manager.linkedVariableChanged(USER_ID, CHAIN_BOX, true, 1), "nothing moved");
            assertTrue(manager.linkedVariableChanged(USER_ID, CHAIN_BOX, true, 0));
        }
    }
}
