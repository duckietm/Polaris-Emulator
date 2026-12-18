package polaris.hotel.quests;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntFunction;
import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.items.interactions.InteractionWiredExtra;
import polaris.hotel.items.interactions.wired.extra.WiredExtraDailyTask;
import polaris.hotel.items.interactions.wired.extra.WiredExtraQuest;
import polaris.hotel.items.interactions.wired.extra.WiredExtraQuestChain;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.WiredVariableDefinitionInfo;
import polaris.hotel.rooms.variables.RoomUserVariableManager;
import polaris.hotel.users.User;

/**
 * The quest, quest chain and daily task wired variables as AIR's editors describe them ({@code QuestVariable},
 * {@code QuestChainVariable}, {@code DailyTaskVariable}): a user variable named by the box whose value is the user's
 * real progress, read from and written through the {@link QuestManager} / {@link DailyTaskManager}.
 *
 * <ul>
 *   <li>Quest: the progress on the quest with that code ({@code campaign.code}, or a code unique in the hotel). Held
 *       once the quest is started. A write tracks the quest if needed and sets its progress; reaching the goal
 *       completes it on the quest manager's normal path (reward, badge, packets).
 *   <li>Quest chain: the number of completed steps of the quests with that chain code (else the campaign of that
 *       code). Held once a step is started. The value only reads; giving the variable starts the current step.
 *   <li>Daily task: today's repeats of the task with that code (or id), held by every user in the room; a write sets
 *       them while the task is open, the user still claims the reward.
 * </ul>
 *
 * <p>Wired only writes quests and daily tasks whose goal type is {@code wired} and whose goal data names the room
 * (its id in a comma or space separated list, or {@code *}). Any other quest or task reads only, so a room cannot
 * hand out the hotel's quest rewards. Holders are users in the room; pets and bots never hold these variables.</p>
 */
public final class WiredQuestVariables {
    /** The availability the linked variables report: they live with the hotel's quest tables, not the room. */
    private static final int AVAILABILITY = 0;

    private static final Runnable NOTHING = () -> {};

    /**
     * The (user, box) pairs a watch on this thread already covers: a quest completed inside a wired write, or a daily
     * task counted inside a quest's completion, is heard once, by the outermost watch.
     */
    private static final ThreadLocal<Set<Long>> WATCHED = ThreadLocal.withInitial(HashSet::new);

    public enum Kind {
        QUEST,
        CHAIN,
        DAILY_TASK
    }

    /** The managers a linked variable reads and writes; either may be missing (then nothing is held). */
    public record Managers(QuestManager quests, DailyTaskManager dailyTasks) {
        public static Managers hotel() {
            GameEnvironment environment = WiredPlatform.gameEnvironment();
            return environment == null
                    ? new Managers(null, null)
                    : new Managers(environment.getQuestManager(), environment.getDailyTaskManager());
        }
    }

    private WiredQuestVariables() {}

    public static Kind kindOf(InteractionWiredExtra box) {
        if (box instanceof WiredExtraDailyTask) return Kind.DAILY_TASK;
        if (box instanceof WiredExtraQuestChain) return Kind.CHAIN;
        if (box instanceof WiredExtraQuest) return Kind.QUEST;
        return null;
    }

    /** The quest, chain or task code the box was saved with. */
    static String codeOf(InteractionWiredExtra box) {
        String code =
                switch (box) {
                    case WiredExtraDailyTask daily -> daily.getTaskName();
                    case WiredExtraQuest quest -> quest.getQuestName();
                    case WiredExtraQuestChain chain -> chain.getQuestName();
                    case null, default -> null;
                };
        return code == null ? "" : code.trim();
    }

    private static String nameOf(InteractionWiredExtra box) {
        String name =
                switch (box) {
                    case WiredExtraDailyTask daily -> daily.getVariableName();
                    case WiredExtraQuest quest -> quest.getVariableName();
                    case WiredExtraQuestChain chain -> chain.getVariableName();
                    case null, default -> null;
                };
        return name == null ? "" : name.trim();
    }

    /**
     * Whether the box is a variable of its own: it has a name and a code, as AIR's editor saves it. A box without
     * them keeps its older use as an add-on of the user counter it stands on.
     */
    public static boolean isLinked(InteractionWiredExtra box) {
        return kindOf(box) != null && !nameOf(box).isEmpty() && !codeOf(box).isEmpty();
    }

    public static WiredVariableDefinitionInfo definitionInfo(InteractionWiredExtra box) {
        return isLinked(box)
                ? new WiredVariableDefinitionInfo(box.getId(), nameOf(box), true, AVAILABILITY, false, false)
                : null;
    }

    // ------------------------------------------------------------------ resolution

    /** The quest a code names: {@code campaign.code} first, then a code no other campaign uses. */
    static Quest resolveQuest(QuestManager quests, String code) {
        if (quests == null || code == null || code.isEmpty()) {
            return null;
        }
        Quest byKey = null;
        Quest byCode = null;
        int codeMatches = 0;
        for (Quest quest : quests.definitions()) {
            if (code.equals(quest.getCampaignCode() + "." + quest.getCode())) {
                byKey = quest;
            }
            if (code.equals(quest.getCode())) {
                byCode = quest;
                codeMatches++;
            }
        }
        if (byKey != null) {
            return byKey;
        }
        return codeMatches == 1 ? byCode : null;
    }

    /** The steps of a chain in order: the quests with that chain code, else the campaign with that code. */
    static List<Quest> resolveChain(QuestManager quests, String code) {
        if (quests == null || code == null || code.isEmpty()) {
            return List.of();
        }
        List<Quest> steps = new ArrayList<>();
        for (Quest quest : quests.definitions()) {
            if (!quest.isDaily() && code.equals(quest.getChainCode())) {
                steps.add(quest);
            }
        }
        if (steps.isEmpty()) {
            for (Quest quest : quests.getCampaigns().getOrDefault(code, List.of())) {
                if (!quest.isDaily()) {
                    steps.add(quest);
                }
            }
        }
        steps.sort(Comparator.comparingInt(Quest::getSortOrder).thenComparingInt(Quest::getId));
        return steps;
    }

    /** The daily task a code names: by its code, else by its id (AIR's input hints at digits). */
    static DailyTask resolveTask(DailyTaskManager dailyTasks, String code) {
        if (dailyTasks == null || code == null || code.isEmpty()) {
            return null;
        }
        DailyTask byCode = null;
        int codeMatches = 0;
        for (DailyTask task : dailyTasks.getTasks()) {
            if (code.equals(task.getCode())) {
                byCode = task;
                codeMatches++;
            }
        }
        if (codeMatches == 1) {
            return byCode;
        }
        if (codeMatches == 0 && code.chars().allMatch(c -> c >= '0' && c <= '9') && code.length() <= 9) {
            return dailyTasks.getTask(Integer.parseInt(code));
        }
        return null;
    }

    /** Whether wired may move a quest or task with this goal in this room. */
    static boolean wiredMayWrite(QuestGoalType goalType, String goalData, int roomId) {
        if (goalType != QuestGoalType.WIRED || goalData == null || roomId <= 0) {
            return false;
        }
        String wanted = Integer.toString(roomId);
        for (String entry : goalData.split("[,;\\s]+")) {
            if (entry.equals("*") || entry.equals(wanted)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ reads

    /** The user behind a holder key while they are in the room, else null (pets and bots hold nothing). */
    private static User present(Room room, int holder) {
        return room == null || holder <= 0 ? null : room.getUser(holder);
    }

    public static boolean has(Managers managers, Room room, InteractionWiredExtra box, int holder) {
        return value(managers, room, box, holder) != null;
    }

    /** The holder's value, or null when they do not hold the variable. */
    public static Integer value(Managers managers, Room room, InteractionWiredExtra box, int holder) {
        if (managers == null || !isLinked(box) || present(room, holder) == null) {
            return null;
        }
        String code = codeOf(box);
        return switch (kindOf(box)) {
            case QUEST -> {
                Quest quest = resolveQuest(managers.quests(), code);
                UserQuestProgress entry = quest == null
                        ? null
                        : managers.quests().stateFor(holder).get(quest.getId());
                yield entry == null ? null : questValue(quest, entry);
            }
            case CHAIN -> {
                List<Quest> steps = resolveChain(managers.quests(), code);
                if (steps.isEmpty()) {
                    yield null;
                }
                QuestManager.UserQuestState state = managers.quests().stateFor(holder);
                boolean started = false;
                int completed = 0;
                for (Quest step : steps) {
                    UserQuestProgress entry = state.get(step.getId());
                    started |= entry != null;
                    if (entry != null && entry.isCompleted()) {
                        completed++;
                    }
                }
                yield started ? completed : null;
            }
            case DAILY_TASK -> {
                DailyTask task = resolveTask(managers.dailyTasks(), code);
                yield task == null
                        ? null
                        : dailyValue(task, managers.dailyTasks().stateFor(holder));
            }
        };
    }

    /** A task's value in one day's state: its repeats, or the requirement once completed or claimed. */
    private static int dailyValue(DailyTask task, DailyTaskManager.UserDailyTasks day) {
        UserDailyTaskState state = day.get(task.getId());
        if (state == null) {
            return 0;
        }
        return state.isOpen() ? Math.min(state.getRepeats(), task.getRequiredRepeats()) : task.getRequiredRepeats();
    }

    private static int questValue(Quest quest, UserQuestProgress entry) {
        return entry.isCompleted() ? quest.getGoalCount() : Math.clamp(entry.getProgress(), 0, quest.getGoalCount());
    }

    /** When the holder started the quest (the chain's first step), or today's start for a daily task. */
    public static int createdAt(Managers managers, Room room, InteractionWiredExtra box, int holder) {
        return time(managers, room, box, holder, false);
    }

    /** When the quest (a chain step) last started or completed, or today's start for a daily task. */
    public static int updatedAt(Managers managers, Room room, InteractionWiredExtra box, int holder) {
        return time(managers, room, box, holder, true);
    }

    private static int time(Managers managers, Room room, InteractionWiredExtra box, int holder, boolean latest) {
        if (!has(managers, room, box, holder)) {
            return 0;
        }
        String code = codeOf(box);
        List<Quest> quests =
                switch (kindOf(box)) {
                    case QUEST -> List.of(resolveQuest(managers.quests(), code));
                    case CHAIN -> resolveChain(managers.quests(), code);
                    case DAILY_TASK -> List.of();
                };
        if (quests.isEmpty()) {
            return (int)
                    LocalDate.now(ZoneOffset.UTC).atStartOfDay(ZoneOffset.UTC).toEpochSecond();
        }
        QuestManager.UserQuestState state = managers.quests().stateFor(holder);
        int result = 0;
        for (Quest quest : quests) {
            UserQuestProgress entry = state.get(quest.getId());
            if (entry == null) {
                continue;
            }
            int at = latest ? Math.max(entry.getAcceptedAt(), entry.getCompletedAt()) : entry.getAcceptedAt();
            if (at > 0 && (result == 0 || (latest ? at > result : at < result))) {
                result = at;
            }
        }
        return result;
    }

    // ------------------------------------------------------------------ writes

    /**
     * Gives the variable: a quest is started (and set to {@code value} above 0), a chain's current step is started.
     * A holder who has it already only changes with {@code overrideExisting}, as a write. True when the user's quest or
     * task state changed.
     */
    public static boolean give(
            Managers managers,
            Room room,
            InteractionWiredExtra box,
            int holder,
            Integer value,
            boolean overrideExisting) {
        User user = present(room, holder);
        if (managers == null || !isLinked(box) || user == null) {
            return false;
        }
        boolean held = has(managers, room, box, holder);
        if (held && !overrideExisting) {
            return false;
        }
        String code = codeOf(box);
        return switch (kindOf(box)) {
            case QUEST -> {
                if (held) {
                    yield value != null && update(managers, room, box, holder, value);
                }
                Quest quest = resolveQuest(managers.quests(), code);
                if (quest == null || !wiredMayWrite(quest.getGoalType(), quest.getGoalData(), room.getId())) {
                    yield false;
                }
                if (!managers.quests().accept(user, quest.getId())) {
                    yield false;
                }
                if (value != null && value > 0) {
                    managers.quests().setWiredProgress(user, quest, value);
                }
                yield true;
            }
            case CHAIN -> startCurrentStep(managers.quests(), room, user, resolveChain(managers.quests(), code));
            case DAILY_TASK -> value != null && update(managers, room, box, holder, value);
        };
    }

    /** Writes the holder's value; the chain's value only reads. True when the user's quest or task state changed. */
    public static boolean update(Managers managers, Room room, InteractionWiredExtra box, int holder, int value) {
        User user = present(room, holder);
        if (managers == null || !isLinked(box) || user == null) {
            return false;
        }
        String code = codeOf(box);
        return switch (kindOf(box)) {
            case QUEST -> {
                Quest quest = resolveQuest(managers.quests(), code);
                if (quest == null || !wiredMayWrite(quest.getGoalType(), quest.getGoalData(), room.getId())) {
                    yield false;
                }
                UserQuestProgress entry = managers.quests().stateFor(user).get(quest.getId());
                if (entry == null || (entry.isCompleted() && !quest.isDaily())) {
                    yield false;
                }
                // Tracked again first when the user switched quests (or a daily quest of an earlier day starts over).
                if ((!entry.isAccepted() || entry.isCompleted())
                        && !managers.quests().accept(user, quest.getId())) {
                    yield false;
                }
                yield managers.quests().setWiredProgress(user, quest, value);
            }
            case CHAIN -> false;
            case DAILY_TASK -> {
                DailyTask task = resolveTask(managers.dailyTasks(), code);
                yield task != null
                        && wiredMayWrite(task.getGoalType(), task.getGoalData(), room.getId())
                        && managers.dailyTasks().setWiredRepeats(user, task, value);
            }
        };
    }

    private static boolean startCurrentStep(QuestManager quests, Room room, User user, List<Quest> steps) {
        if (quests == null || steps.isEmpty()) {
            return false;
        }
        QuestManager.UserQuestState state = quests.stateFor(user);
        for (Quest step : steps) {
            UserQuestProgress entry = state.get(step.getId());
            if (entry != null && entry.isCompleted()) {
                continue;
            }
            if ((entry != null && entry.isAccepted())
                    || !wiredMayWrite(step.getGoalType(), step.getGoalData(), room.getId())) {
                return false;
            }
            return quests.accept(user, step.getId());
        }
        return false;
    }

    // ------------------------------------------------------------------ changes made outside wired

    /** A box's value for a user before a change, and the thread-local key that marks it watched. */
    private record Before(int boxId, long key, Integer value) {}

    /**
     * Before the quest manager changes the user's quests: the returned action, run once the change is done, fires
     * Variable Changed (and the variables' snapshot) for every quest and chain variable in the user's room whose value
     * moved. Nothing is read when the user is in no room or the room has no such box.
     */
    static Runnable watch(User user, QuestManager quests) {
        return watch(user, new Managers(quests, null), EnumSet.of(Kind.QUEST, Kind.CHAIN), null);
    }

    /** As {@link #watch(User, QuestManager)}, for the daily task variables and the daily task manager. */
    static Runnable watch(User user, DailyTaskManager dailyTasks) {
        return watch(user, new Managers(null, dailyTasks), EnumSet.of(Kind.DAILY_TASK), null);
    }

    /**
     * The UTC day turned for a user whose tasks are still cached for {@code previousDay}: the daily task variables read
     * that day's values before and the new day's after.
     */
    static Runnable watchDayTurn(User user, DailyTaskManager dailyTasks, DailyTaskManager.UserDailyTasks previousDay) {
        return watch(user, new Managers(null, dailyTasks), EnumSet.of(Kind.DAILY_TASK), previousDay);
    }

    /** A wired write through the room's own variables: every linked variable of the user in that room is watched. */
    public static Runnable watch(RoomUserVariableManager variables, Room room, int userId, Managers managers) {
        return watch(room, variables, userId, managers, EnumSet.allOf(Kind.class), null);
    }

    /** The user online, for the day's turn; null when they are not. */
    static User onlineUser(int userId) {
        GameEnvironment environment = WiredPlatform.gameEnvironment();
        return environment == null || environment.getUserManager() == null
                ? null
                : environment.getUserManager().getUser(userId);
    }

    /** Looks users up by id through the hotel, for callers that take a lookup. */
    static IntFunction<User> onlineUsers() {
        return WiredQuestVariables::onlineUser;
    }

    private static Runnable watch(
            User user, Managers managers, Set<Kind> kinds, DailyTaskManager.UserDailyTasks previousDay) {
        if (user == null || user.getUserInfo() == null) {
            return NOTHING;
        }
        Room room = user.getUserInfo().getCurrentRoom();
        return room == null
                ? NOTHING
                : watch(room, room.getUserVariableManager(), user.getUserInfo().getId(), managers, kinds, previousDay);
    }

    private static Runnable watch(
            Room room,
            RoomUserVariableManager variables,
            int userId,
            Managers managers,
            Set<Kind> kinds,
            DailyTaskManager.UserDailyTasks previousDay) {
        if (room == null || variables == null || userId <= 0 || room.getRoomSpecialTypes() == null) {
            return NOTHING;
        }
        Set<Long> watched = WATCHED.get();
        List<Before> before = new ArrayList<>();
        for (InteractionWiredExtra box : room.getRoomSpecialTypes().getExtras()) {
            Kind kind = kindOf(box);
            if (kind == null || !kinds.contains(kind) || !isLinked(box)) {
                continue;
            }
            long key = ((long) userId << 32) | (box.getId() & 0xFFFF_FFFFL);
            if (!watched.add(key)) {
                continue;
            }
            before.add(new Before(box.getId(), key, valueBefore(managers, room, box, userId, previousDay)));
        }
        if (before.isEmpty()) {
            return NOTHING;
        }
        return () -> {
            for (Before entry : before) {
                watched.remove(entry.key());
            }
            for (Before entry : before) {
                variables.linkedVariableChanged(userId, entry.boxId(), entry.value() != null, entry.value());
            }
        };
    }

    private static Integer valueBefore(
            Managers managers,
            Room room,
            InteractionWiredExtra box,
            int userId,
            DailyTaskManager.UserDailyTasks previousDay) {
        if (previousDay == null || kindOf(box) != Kind.DAILY_TASK) {
            return value(managers, room, box, userId);
        }
        if (present(room, userId) == null) {
            return null;
        }
        DailyTask task = resolveTask(managers.dailyTasks(), codeOf(box));
        return task == null ? null : dailyValue(task, previousDay);
    }
}
