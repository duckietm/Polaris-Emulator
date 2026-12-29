package polaris.hotel.quests;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.campaign.CampaignSchedule;
import polaris.hotel.messenger.FriendActivityNotifier;
import polaris.hotel.users.User;
import polaris.messages.outgoing.quests.DailyQuestComposer;
import polaris.messages.outgoing.quests.QuestCompletedComposer;
import polaris.messages.outgoing.quests.QuestComposer;
import polaris.messages.outgoing.quests.QuestExpiredComposer;
import polaris.messages.outgoing.quests.QuestsComposer;
import polaris.messages.outgoing.quests.SeasonalQuestsComposer;

/**
 * The AIR 13 quest engine: campaign quests (one current quest per campaign), the daily quest pool and
 * the progress hooks. Definitions live in `quests`, progress in `users_quests`.
 */
public class QuestManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(QuestManager.class);

    /** Per-user quest state, cached while the user is online. */
    public static final class UserQuestState {
        private final int userId;
        private final Map<Integer, UserQuestProgress> progress = new ConcurrentHashMap<>();
        private final boolean unread;

        public UserQuestState(int userId) {
            this(userId, false);
        }

        private UserQuestState(int userId, boolean unread) {
            this.userId = userId;
            this.unread = unread;
        }

        /** Whether the database could not be read: it shows no quest done, and none may be accepted on it. */
        boolean isUnread() {
            return this.unread;
        }

        public int getUserId() {
            return this.userId;
        }

        public UserQuestProgress get(int questId) {
            return this.progress.get(questId);
        }

        public UserQuestProgress getOrCreate(int questId) {
            return this.progress.computeIfAbsent(questId, id -> new UserQuestProgress(id, 0, false, 0, 0));
        }

        /** The quest the tracker follows, at most one at a time. */
        public UserQuestProgress accepted() {
            for (UserQuestProgress entry : this.progress.values()) {
                if (entry.isAccepted() && !entry.isCompleted()) {
                    return entry;
                }
            }
            return null;
        }

        public boolean isCompleted(int questId) {
            UserQuestProgress entry = this.progress.get(questId);
            return entry != null && entry.isCompleted();
        }

        public int completedCount(List<Quest> quests) {
            int count = 0;
            for (Quest quest : quests) {
                if (this.isCompleted(quest.getId())) {
                    count++;
                }
            }
            return count;
        }

        public void put(UserQuestProgress entry) {
            this.progress.put(entry.getQuestId(), entry);
        }
    }

    // Built by reload into new collections and swapped in: a reload used to clear them while quest packets read them.
    private volatile Map<Integer, Quest> quests = new LinkedHashMap<>();
    private volatile Map<String, List<Quest>> campaigns = new LinkedHashMap<>();
    private volatile List<Quest> dailyPool = new ArrayList<>();
    private final Map<Integer, UserQuestState> users = new ConcurrentHashMap<>();
    private final boolean persistent;

    public QuestManager() {
        this(true);
        this.reload();
    }

    /** A manager without a database behind it, for tests: definitions and states are registered by hand. */
    protected QuestManager(boolean persistent) {
        this.persistent = persistent;
    }

    public synchronized void reload() {
        Map<Integer, Quest> loadedQuests = new LinkedHashMap<>();
        Map<String, List<Quest>> loadedCampaigns = new LinkedHashMap<>();
        List<Quest> loadedDaily = new ArrayList<>();
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT * FROM quests WHERE enabled = 1 ORDER BY campaign_code, sort_order, id");
                ResultSet set = statement.executeQuery()) {
            CampaignSchedule schedule = CampaignSchedule.load(connection);
            while (set.next()) {
                Quest quest = Quest.fromResultSet(set).scheduledBy(schedule);
                if (quest == null) {
                    continue;
                }
                if (quest.getGoalType() == null) {
                    LOGGER.warn("Quest {} has an unknown goal type, skipped", quest.getId());
                    continue;
                }
                registerInto(quest, loadedQuests, loadedCampaigns, loadedDaily);
            }
        } catch (SQLException exception) {
            // The quests loaded before stay.
            LOGGER.error("Could not load the quests", exception);
            return;
        }
        this.quests = loadedQuests;
        this.campaigns = loadedCampaigns;
        this.dailyPool = loadedDaily;
        LOGGER.info(
                "Quest Manager -> Loaded! ({} quests in {} campaigns, {} daily)",
                this.quests.size(),
                this.campaigns.size(),
                this.dailyPool.size());
    }

    /** Registers a definition. */
    public synchronized void register(Quest quest) {
        registerInto(quest, this.quests, this.campaigns, this.dailyPool);
    }

    private static void registerInto(
            Quest quest, Map<Integer, Quest> quests, Map<String, List<Quest>> campaigns, List<Quest> dailyPool) {
        quests.put(quest.getId(), quest);
        if (quest.isDaily()) {
            dailyPool.add(quest);
            dailyPool.sort(Comparator.comparingInt(Quest::getSortOrder).thenComparingInt(Quest::getId));
            return;
        }
        List<Quest> chain = campaigns.computeIfAbsent(quest.getCampaignCode(), _ -> new ArrayList<>());
        chain.add(quest);
        chain.sort(Comparator.comparingInt(Quest::getSortOrder).thenComparingInt(Quest::getId));
    }

    public Quest getQuest(int id) {
        return this.quests.get(id);
    }

    public Map<String, List<Quest>> getCampaigns() {
        return Collections.unmodifiableMap(this.campaigns);
    }

    public List<Quest> getDailyPool() {
        return Collections.unmodifiableList(this.dailyPool);
    }

    // ------------------------------------------------------------------ user state

    public UserQuestState stateFor(User user) {
        return this.stateFor(user.getUserInfo().getId());
    }

    public UserQuestState stateFor(int userId) {
        // A state that could not be read is not kept, so the next call reads again: an empty one kept here offered the
        // completed quests, and their rewards, a second time.
        UserQuestState state = this.users.computeIfAbsent(userId, this::load);
        return state != null ? state : new UserQuestState(userId, true);
    }

    public void unload(int userId) {
        this.users.remove(userId);
    }

    /** The user's stored quests; null when the database could not be read. */
    UserQuestState load(int userId) {
        UserQuestState state = new UserQuestState(userId);
        if (!this.persistent) {
            return state;
        }
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement =
                        connection.prepareStatement("SELECT * FROM users_quests WHERE user_id = ?")) {
            statement.setInt(1, userId);
            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    state.put(new UserQuestProgress(
                            set.getInt("quest_id"),
                            set.getInt("progress"),
                            set.getBoolean("accepted"),
                            set.getInt("accepted_at"),
                            set.getInt("completed_at")));
                }
            }
        } catch (SQLException exception) {
            LOGGER.error("Could not load the quests of user {}", userId, exception);
            return null;
        }
        return state;
    }

    protected void save(int userId, UserQuestProgress entry) {
        if (!this.persistent) {
            return;
        }
        Emulator.getThreading().run(() -> {
            synchronized (entry.storeLock()) {
                if (entry.isCompleted()) {
                    return;
                }
                try (Connection connection =
                        Emulator.getDatabase().getDataSource().getConnection()) {
                    write(connection, userId, entry);
                } catch (SQLException exception) {
                    LOGGER.error("Could not save quest {} of user {}", entry.getQuestId(), userId, exception);
                }
            }
        });
    }

    private static boolean write(Connection connection, int userId, UserQuestProgress entry) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO users_quests (user_id, quest_id, progress, accepted, accepted_at, completed_at)"
                        + " VALUES (?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE progress = VALUES(progress),"
                        + " accepted = VALUES(accepted), accepted_at = VALUES(accepted_at),"
                        + " completed_at = VALUES(completed_at)")) {
            statement.setInt(1, userId);
            statement.setInt(2, entry.getQuestId());
            statement.setInt(3, entry.getProgress());
            statement.setBoolean(4, entry.isAccepted());
            statement.setInt(5, entry.getAcceptedAt());
            statement.setInt(6, entry.getCompletedAt());
            statement.execute();
            return true;
        }
    }

    /** Stores a completed quest together with its rewards; false when the database refused it. */
    boolean storeCompletion(int userId, UserQuestProgress entry, List<PendingReward> rewards) {
        PendingRewardStore store = this.persistent ? PendingRewardStore.ofHotel() : null;
        if (store == null) {
            this.save(userId, entry);
            return true;
        }
        synchronized (entry.storeLock()) {
            try {
                return store.store(connection -> write(connection, userId, entry), rewards, now());
            } catch (SQLException | RuntimeException exception) {
                LOGGER.error("Could not complete quest {} of user {}", entry.getQuestId(), userId, exception);
                return false;
            }
        }
    }

    /** Ledger id of a quest's rewards: fixed per user, quest and completion, a daily quest can be completed again. */
    static String rewardOperationId(int userId, int questId, int completedAt, String part) {
        return "quest:" + userId + ":" + questId + ":" + completedAt + ":" + part;
    }

    // ------------------------------------------------------------------ wire helpers

    /**
     * The current quest of a campaign: the first one the user has not completed. One that ended before is missed and
     * skipped; null when the campaign is done, or when its next quest has not started yet.
     */
    public Quest currentQuest(String campaignCode, UserQuestState state) {
        List<Quest> chain = this.campaigns.get(campaignCode);
        if (chain == null) {
            return null;
        }
        int now = now();
        for (Quest quest : chain) {
            if (!state.isCompleted(quest.getId()) && !quest.hasEnded(now)) {
                return quest.isOpen(now) ? quest : null;
            }
        }
        return null;
    }

    private static boolean isCompletedCampaign(List<Quest> chain, UserQuestState state) {
        return state.completedCount(chain) == chain.size();
    }

    private static int now() {
        return (int) Instant.now().getEpochSecond();
    }

    /**
     * Stops the tracked quest when its end date has passed; the client tells the player it expired. Its progress stays
     * but no longer counts.
     */
    private void expireTracked(User user, UserQuestState state) {
        UserQuestProgress entry;
        Quest quest;
        synchronized (state) {
            entry = state.accepted();
            quest = entry == null ? null : this.quests.get(entry.getQuestId());
            int now = now();
            if (quest == null || !quest.hasEnded(now)) {
                return;
            }
            entry.setAccepted(false, now);
        }
        this.save(state.getUserId(), entry);
        user.getClient().sendResponse(new QuestExpiredComposer(true, this.toWire(quest, state)));
    }

    public QuestsComposer.Quest toWire(Quest quest, UserQuestState state) {
        List<Quest> chain =
                quest.isDaily() ? this.dailyPool : this.campaigns.getOrDefault(quest.getCampaignCode(), List.of());
        UserQuestProgress entry = state.get(quest.getId());
        int completedInCampaign = quest.isDaily() ? this.completedTodayCount(state) : state.completedCount(chain);
        int completedSteps = entry == null ? 0 : Math.min(entry.getProgress(), quest.getGoalCount());
        if (entry != null && entry.isCompleted()) {
            completedSteps = quest.getGoalCount();
        }
        return new QuestsComposer.Quest(
                quest.getCampaignCode(),
                completedInCampaign,
                chain.size(),
                quest.getRewardType(),
                quest.getId(),
                entry != null && entry.isAccepted() && !entry.isCompleted(),
                quest.getTypeCode(),
                quest.getImageVersion(),
                quest.getRewardAmount(),
                quest.getCode(),
                completedSteps,
                quest.getGoalCount(),
                quest.getSortOrder(),
                quest.getCatalogPageName(),
                quest.getChainCode(),
                quest.isEasy(),
                quest.isSeasonal(),
                quest.isSeasonal() ? this.secondsLeft(quest, entry) : 0);
    }

    /** The countdown of a seasonal quest: to its end date, or without one from the moment it was accepted. */
    private int secondsLeft(Quest quest, UserQuestProgress entry) {
        if (quest.getEndsAt() > 0) {
            return Math.max(0, quest.getEndsAt() - now());
        }
        if (entry == null || !entry.isAccepted() || entry.getAcceptedAt() < 1) {
            return quest.getSeasonalSeconds();
        }
        return Math.max(0, quest.getSeasonalSeconds() - (Emulator.getIntUnixTimestamp() - entry.getAcceptedAt()));
    }

    /** A completed campaign is an entry with id 0 and completed == total; the client shows "completed". */
    static QuestsComposer.Quest completedCampaignWire(String campaignCode, int questCount) {
        return completedCampaignWire(campaignCode, questCount, 0);
    }

    /**
     * The seasonal calendar places every entry on the day of its sort order, a finished day too
     * (Calendar.onQuests reads it from the completed entry), so a completed seasonal campaign keeps
     * the sort order of its last quest.
     */
    static QuestsComposer.Quest completedCampaignWire(String campaignCode, int questCount, int sortOrder) {
        return new QuestsComposer.Quest(
                campaignCode,
                questCount,
                questCount,
                0,
                0,
                false,
                "",
                "",
                0,
                "",
                0,
                0,
                sortOrder,
                "",
                "",
                false,
                false,
                0);
    }

    /** A campaign of the seasonal calendar: its quests carry a seasonal countdown. */
    static boolean isSeasonalCampaign(List<Quest> chain) {
        for (Quest quest : chain) {
            if (quest.isSeasonal()) {
                return true;
            }
        }
        return false;
    }

    /** One entry per campaign, the official list layout; seasonal campaigns go to the seasonal list. */
    public List<QuestsComposer.Quest> campaignEntries(User user) {
        UserQuestState state = this.stateFor(user);
        List<QuestsComposer.Quest> entries = new ArrayList<>();
        for (Map.Entry<String, List<Quest>> campaign : this.campaigns.entrySet()) {
            Quest current = this.currentQuest(campaign.getKey(), state);
            if (current == null) {
                if (!isSeasonalCampaign(campaign.getValue()) && isCompletedCampaign(campaign.getValue(), state)) {
                    entries.add(completedCampaignWire(
                            campaign.getKey(), campaign.getValue().size()));
                }
            } else if (!current.isSeasonal()) {
                entries.add(this.toWire(current, state));
            }
        }
        return entries;
    }

    public List<QuestsComposer.Quest> seasonalEntries(User user) {
        UserQuestState state = this.stateFor(user);
        List<QuestsComposer.Quest> entries = new ArrayList<>();
        for (Map.Entry<String, List<Quest>> campaign : this.campaigns.entrySet()) {
            List<Quest> chain = campaign.getValue();
            Quest current = this.currentQuest(campaign.getKey(), state);
            if (current != null && current.isSeasonal()) {
                entries.add(this.toWire(current, state));
            } else if (current == null && isSeasonalCampaign(chain) && isCompletedCampaign(chain, state)) {
                entries.add(completedCampaignWire(
                        campaign.getKey(), chain.size(), chain.getLast().getSortOrder()));
            }
        }
        return entries;
    }

    // ------------------------------------------------------------------ actions

    public void sendQuests(User user, boolean openWindow) {
        this.expireTracked(user, this.stateFor(user));
        user.getClient().sendResponse(new QuestsComposer(this.campaignEntries(user), openWindow));
    }

    public void sendSeasonalQuests(User user) {
        this.expireTracked(user, this.stateFor(user));
        user.getClient().sendResponse(new SeasonalQuestsComposer(this.seasonalEntries(user)));
    }

    /** OpenQuestTracker: the client asks for the quest it should track. */
    public void sendTrackedQuest(User user) {
        UserQuestState state = this.stateFor(user);
        this.expireTracked(user, state);
        UserQuestProgress accepted = state.accepted();
        if (accepted == null) {
            return;
        }
        Quest quest = this.quests.get(accepted.getQuestId());
        if (quest != null) {
            user.getClient().sendResponse(new QuestComposer(this.toWire(quest, state)));
        }
    }

    /**
     * OpenQuestTracker (AIR's "get current quest"): the client sends it from the completion dialog's "next quest" button
     * and after the tracker's completion animation. A tracked quest is sent again; with none, the next quest of the
     * campaign the user completed last is accepted, so a chain goes on one step at a time. Daily quests and the
     * seasonal calendar (one quest per day) never start by themselves. True when a quest was sent or started.
     */
    public boolean openTracker(User user) {
        UserQuestState state = this.stateFor(user);
        this.expireTracked(user, state);
        if (state.accepted() != null) {
            this.sendTrackedQuest(user);
            return true;
        }
        Quest last = this.lastCompletedCampaignQuest(state);
        if (last == null) {
            return false;
        }
        Quest next = this.currentQuest(last.getCampaignCode(), state);
        return next != null && !next.isSeasonal() && !next.isDaily() && this.accept(user, next.getId());
    }

    /** The campaign quest (not daily, not seasonal) the user completed most recently, null when none. */
    private Quest lastCompletedCampaignQuest(UserQuestState state) {
        Quest last = null;
        int lastAt = 0;
        for (UserQuestProgress entry : state.progress.values()) {
            Quest quest = this.quests.get(entry.getQuestId());
            if (quest == null || quest.isDaily() || quest.isSeasonal() || !entry.isCompleted()) {
                continue;
            }
            boolean later = entry.getCompletedAt() > lastAt
                    || (entry.getCompletedAt() == lastAt && last != null && quest.getSortOrder() > last.getSortOrder());
            if (last == null || later) {
                last = quest;
                lastAt = entry.getCompletedAt();
            }
        }
        return last;
    }

    /** StartCampaign: accept the current quest of the campaign (the tracker auto-start of the default one). */
    public boolean startCampaign(User user, String campaignCode) {
        Quest quest = this.currentQuest(campaignCode, this.stateFor(user));
        return quest != null && this.accept(user, quest.getId());
    }

    /** AcceptQuest / ActivateQuest. Only one quest is tracked at a time; the previous one is cancelled. */
    public boolean accept(User user, int questId) {
        Quest quest = this.quests.get(questId);
        if (quest == null) {
            return false;
        }
        UserQuestState state = this.stateFor(user);
        if (state.isUnread()) {
            return false;
        }
        if (quest.isDaily()
                ? this.completedToday(state, quest) || !quest.isOpen(now())
                : this.currentQuest(quest.getCampaignCode(), state) != quest) {
            return false;
        }
        this.expireTracked(user, state);
        Runnable announce = WiredQuestVariables.watch(user, this);
        try {
            this.acceptChecked(user, quest, state);
        } finally {
            announce.run();
        }
        return true;
    }

    private void acceptChecked(User user, Quest quest, UserQuestState state) {
        int questId = quest.getId();
        int now = Emulator.getIntUnixTimestamp();
        UserQuestProgress previous = state.accepted();
        if (previous != null && previous.getQuestId() != questId) {
            previous.setAccepted(false, now);
            this.save(state.getUserId(), previous);
            Quest previousQuest = this.quests.get(previous.getQuestId());
            if (previousQuest != null) {
                user.getClient().sendResponse(new QuestExpiredComposer(false, this.toWire(previousQuest, state)));
            }
        }
        UserQuestProgress entry = state.getOrCreate(questId);
        if (quest.isDaily() && entry.isCompleted()) {
            // a daily quest completed on an earlier day starts over
            entry.setCompletedAt(0);
            entry.setProgress(0);
        }
        entry.setAccepted(true, now);
        this.save(state.getUserId(), entry);
        user.getClient().sendResponse(new QuestComposer(this.toWire(quest, state)));
    }

    /** RejectQuest: stop tracking; the progress is kept so the user can resume later. */
    public boolean cancel(User user, int questId) {
        UserQuestState state = this.stateFor(user);
        UserQuestProgress entry = state.get(questId);
        Quest quest = this.quests.get(questId);
        if (entry == null || quest == null || !entry.isAccepted()) {
            return false;
        }
        entry.setAccepted(false, Emulator.getIntUnixTimestamp());
        this.save(state.getUserId(), entry);
        user.getClient().sendResponse(new QuestExpiredComposer(false, this.toWire(quest, state)));
        return true;
    }

    /** CancelDailyQuest: the daily widget's cancel has no argument. */
    public boolean cancelDaily(User user) {
        UserQuestProgress accepted = this.stateFor(user).accepted();
        if (accepted == null) {
            return false;
        }
        Quest quest = this.quests.get(accepted.getQuestId());
        if (quest == null || !quest.isDaily()) {
            return false;
        }
        return this.cancel(user, quest.getId());
    }

    // ------------------------------------------------------------------ daily quest

    static int startOfTodayUtc() {
        return (int) LocalDate.now(ZoneOffset.UTC).atStartOfDay(ZoneOffset.UTC).toEpochSecond();
    }

    private boolean completedToday(UserQuestState state, Quest quest) {
        UserQuestProgress entry = state.get(quest.getId());
        return entry != null && entry.isCompleted() && entry.getCompletedAt() >= startOfTodayUtc();
    }

    private int completedTodayCount(UserQuestState state) {
        int count = 0;
        for (Quest quest : this.dailyPool) {
            if (this.completedToday(state, quest)) {
                count++;
            }
        }
        return count;
    }

    /** The daily quests still open today, by difficulty. */
    public List<Quest> openDailyQuests(UserQuestState state, boolean easy) {
        List<Quest> open = new ArrayList<>();
        int now = now();
        for (Quest quest : this.dailyPool) {
            if (quest.isEasy() == easy && quest.isOpen(now) && !this.completedToday(state, quest)) {
                open.add(quest);
            }
        }
        return open;
    }

    /** GetDailyQuest(easy, index): the accepted daily quest wins, else the index-th open one. */
    public DailyQuestComposer dailyQuest(User user, boolean easy, int index) {
        UserQuestState state = this.stateFor(user);
        this.expireTracked(user, state);
        List<Quest> easyOpen = this.openDailyQuests(state, true);
        List<Quest> hardOpen = this.openDailyQuests(state, false);
        UserQuestProgress accepted = state.accepted();
        Quest quest = null;
        if (accepted != null) {
            Quest tracked = this.quests.get(accepted.getQuestId());
            if (tracked != null && tracked.isDaily()) {
                quest = tracked;
            }
        }
        if (quest == null) {
            List<Quest> pool = easy ? easyOpen : hardOpen;
            if (!pool.isEmpty()) {
                quest = pool.get(Math.floorMod(Math.max(0, index), pool.size()));
            }
        }
        return new DailyQuestComposer(
                quest == null ? null : this.toWire(quest, state), easyOpen.size(), hardOpen.size());
    }

    public void sendDailyQuest(User user, boolean easy, int index) {
        user.getClient().sendResponse(this.dailyQuest(user, easy, index));
    }

    // ------------------------------------------------------------------ progress

    /** Adds progress to the tracked quest when its goal matches; completes it and pays the reward. */
    public void progress(User user, QuestGoalType goalType, int amount) {
        if (user == null || goalType == null || amount < 1 || this.quests.isEmpty()) {
            return;
        }
        UserQuestState state = this.stateFor(user);
        this.expireTracked(user, state);
        UserQuestProgress tracked = state.accepted();
        Quest trackedQuest = tracked == null ? null : this.quests.get(tracked.getQuestId());
        if (trackedQuest == null || trackedQuest.getGoalType() != goalType) {
            return;
        }
        // The quest and chain variables in the user's room hear the progress, as a wired write would.
        Runnable announce = WiredQuestVariables.watch(user, this);
        try {
            this.progressTracked(user, state, goalType, amount);
        } finally {
            announce.run();
        }
    }

    private void progressTracked(User user, UserQuestState state, QuestGoalType goalType, int amount) {
        UserQuestProgress entry;
        Quest quest;
        boolean completed;
        // Progress and the completion claim happen under the user's state lock: two goals counted at once used to
        // both see the goal reached and both pay the reward. Once claimed the entry is no longer the accepted one,
        // so a concurrent call finds nothing to progress.
        synchronized (state) {
            entry = state.accepted();
            if (entry == null) {
                return;
            }
            quest = this.quests.get(entry.getQuestId());
            if (quest == null || quest.getGoalType() != goalType) {
                return;
            }
            entry.setProgress(entry.getProgress() + amount);
            completed = entry.getProgress() >= quest.getGoalCount();
            if (completed) {
                entry.setProgress(quest.getGoalCount());
                entry.setCompletedAt(Emulator.getIntUnixTimestamp());
                entry.setAccepted(false, entry.getCompletedAt());
            }
        }
        if (completed) {
            this.complete(user, quest, state, entry);
            return;
        }
        this.save(state.getUserId(), entry);
        user.getClient().sendResponse(new QuestComposer(this.toWire(quest, state)));
    }

    /** Every loaded quest definition, for the wired quest variables' lookups by code or chain. */
    Collection<Quest> definitions() {
        return Collections.unmodifiableCollection(this.quests.values());
    }

    /**
     * Sets the progress of the user's tracked quest from a wired quest variable (0..goal). Reaching the goal completes
     * the quest exactly as {@link #progress} does: saved, rewarded, announced. False when the quest is not the tracked
     * one, is already completed, or keeps its progress.
     */
    boolean setWiredProgress(User user, Quest quest, int value) {
        if (user == null || quest == null || this.quests.get(quest.getId()) != quest) {
            return false;
        }
        Runnable announce = WiredQuestVariables.watch(user, this);
        try {
            return this.setWiredProgressChecked(user, quest, value);
        } finally {
            announce.run();
        }
    }

    private boolean setWiredProgressChecked(User user, Quest quest, int value) {
        UserQuestState state = this.stateFor(user);
        this.expireTracked(user, state);
        UserQuestProgress entry;
        boolean completed;
        synchronized (state) {
            entry = state.get(quest.getId());
            int target = Math.clamp(value, 0, quest.getGoalCount());
            if (entry == null || !entry.isAccepted() || entry.isCompleted() || entry.getProgress() == target) {
                return false;
            }
            entry.setProgress(target);
            completed = target >= quest.getGoalCount();
            if (completed) {
                entry.setCompletedAt((int) java.time.Instant.now().getEpochSecond());
                entry.setAccepted(false, entry.getCompletedAt());
            }
        }
        if (completed) {
            this.complete(user, quest, state, entry);
            return true;
        }
        this.save(state.getUserId(), entry);
        user.getClient().sendResponse(new QuestComposer(this.toWire(quest, state)));
        return true;
    }

    /** Pays a quest whose completion {@link #progress} has already claimed. */
    private void complete(User user, Quest quest, UserQuestState state, UserQuestProgress entry) {
        int userId = state.getUserId();
        List<PendingReward> rewards = List.of(
                PendingReward.points(
                        rewardOperationId(userId, quest.getId(), entry.getCompletedAt(), "points"),
                        user,
                        quest.getRewardType(),
                        quest.getRewardAmount(),
                        true),
                new PendingReward(
                        rewardOperationId(userId, quest.getId(), entry.getCompletedAt(), "badge"),
                        userId,
                        QuestRewards.TYPE_BADGE,
                        quest.getRewardBadge(),
                        1));
        if (!this.storeCompletion(userId, entry, rewards)) {
            this.reopen(user, quest, state, entry);
            return;
        }
        QuestRewards.handOut(user, rewards, this.persistent);
        user.getClient().sendResponse(new QuestCompletedComposer(this.toWire(quest, state), true));
        QuestProgressEvents.questCompleted(user);
        FriendActivityNotifier.questCompleted(user, quest.getCampaignCode(), quest.getCode());
    }

    /** Undoes a completion the database refused: nothing was paid, and the next step completes the quest again. */
    private void reopen(User user, Quest quest, UserQuestState state, UserQuestProgress entry) {
        synchronized (state) {
            entry.setCompletedAt(0);
            entry.setProgress(quest.getGoalCount() - 1);
            if (state.accepted() == null) {
                entry.setAccepted(true, now());
            }
        }
        this.save(state.getUserId(), entry);
        user.getClient().sendResponse(new QuestComposer(this.toWire(quest, state)));
    }
}
