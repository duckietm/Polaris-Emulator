package polaris.hotel.users;

import gnu.trove.map.hash.THashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.lang.reflect.Constructor;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.WiredPlatform;
import polaris.hotel.achievements.Achievement;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.achievements.TalentTrackType;
import polaris.hotel.campaign.calendar.CalendarRewardClaimed;
import polaris.hotel.catalog.CatalogItem;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.messenger.ConsoleMessageThrottle;
import polaris.hotel.permissions.Permission;
import polaris.hotel.permissions.RankLimits;
import polaris.hotel.rooms.RoomChatMessageBubbles;
import polaris.hotel.rooms.RoomTrade;
import polaris.hotel.users.cache.UserOfferPurchase;
import polaris.hotel.users.subscriptions.Subscription;
import polaris.messages.incoming.users.UserPreferencePackets;
import polaris.plugin.events.users.subscriptions.UserSubscriptionCreatedEvent;
import polaris.plugin.events.users.subscriptions.UserSubscriptionExtendedEvent;

public class UserStats implements Runnable {

    private static final Logger LOGGER = LoggerFactory.getLogger(UserStats.class);

    public final IntArrayList secretRecipes;
    public final UserNavigatorWindowSettings navigatorWindowSettings;
    public final THashMap<String, Object> cache;
    public final ArrayList<CalendarRewardClaimed> calendarRewardsClaimed;
    public final Int2ObjectMap<UserOfferPurchase> offerCache = new Int2ObjectOpenHashMap<>();
    private final AtomicInteger lastOnlineTime = new AtomicInteger(Emulator.getIntUnixTimestamp());
    private final int sessionStartedAt = this.lastOnlineTime.get();
    private final int previousOnlineTime;
    private final Map<Achievement, Integer> achievementProgress;
    private final Map<Achievement, Integer> achievementCache;
    private static final int RECENT_PURCHASES_LIMIT = 50; // Here you can set the limit of recent items bought
    private final Map<Integer, CatalogItem> recentPurchases;
    private List<Integer> recentPurchaseIds = null;
    private boolean recentPurchasesInitialized = false;
    private final IntArrayList favoriteRooms;
    private final IntArrayList ignoredUsers;
    /** Official BlockedUsersManager list (packets 485 / 697 / 1886 / 2649), keyed by user id. */
    private final IntArrayList blockedUsers;
    /** A script could block hundreds of thousands of ids, one row each. */
    static final int MAX_BLOCKED_USERS = 500;
    /** The same cap for the ignore list: one row per ignored id, loaded at every login. */
    static final int MAX_IGNORED_USERS = 500;

    private final UserWordFilter customWordFilter;
    private IntArrayList roomsVists;
    public int achievementScore;
    public int respectPointsReceived;
    public int respectPointsGiven;
    public int respectPointsToGive;
    public int petRespectPointsToGive;
    /** Official respectReplenishesLeft: how many daily-respect buybacks are left today. */
    public int respectReplenishesLeft;

    public boolean blockFollowing;
    public boolean blockFriendRequests;
    public boolean hideOnline;
    public boolean hideProfile;
    public boolean blockRoomInvites;
    public boolean blockStaffAlerts;
    public boolean preferOldChat;
    public boolean blockCameraFollow;
    public RoomChatMessageBubbles chatColor;
    public int volumeSystem;
    public int volumeFurni;
    public int volumeTrax;
    public int volumeSoundboard;
    /** The WIRED sound volume (trax samples played by wired), 0-100; 100 until the player moves its slider. */
    public int volumeWired = DEFAULT_VOLUME_WIRED;

    public int chatMode;
    public int chatBubbleWidth;
    public int chatScrollSpeed;
    /** The chat text size (AIR chatFontSizeMode), 0-4; -1 until the player picks one. */
    public int chatFontSize = UserPreferencePackets.CHAT_FONT_SIZE_UNSET;

    public int onlineIndicatorPreference;
    public boolean wiredWhisperDisabled;
    /** The official wired menu preferences as {@code UserPreferencePackets.WiredMenuPreferences} encodes them; "" until saved. */
    public String wiredMenuPreferences = "";
    /** The playtest switch of {@link #wiredMenuPreferences}, kept apart so room checks read it cheaply. */
    private volatile boolean playTestMode;
    /** Official UserInfo.accountSafetyLocked / AccountSafetyLockStatusChange (1243). */
    public boolean safetyLocked;
    /** Official ModToolPreferences (31): the issue handler window geometry. */
    public int modToolWindowX;

    public int modToolWindowY;
    public int modToolWindowWidth;
    public int modToolWindowHeight;
    public int guild;
    public List<Integer> guilds;
    public String[] tags;
    public IntArrayList votedRooms;
    public int loginStreak;
    public int rentedItemId;
    public int rentedTimeEnd;
    public int hofPoints;
    public boolean ignorePets;
    public boolean ignoreBots;
    public int citizenshipLevel;
    public int helpersLevel;
    public boolean perkTrade;
    public long roomEnterTimestamp;
    // Room id and wall clock millis of the last room open; drive the room entry throttle.
    public volatile int roomOpenedId;
    public volatile long roomOpenedAtMillis;
    public AtomicInteger chatCounter = new AtomicInteger(0);
    public final AtomicBoolean singingPirate = new AtomicBoolean(false);
    public long lastChat;
    private final ConsoleMessageThrottle consoleThrottle = new ConsoleMessageThrottle();
    public long lastUsersSearched;
    /** The new user tour is over. */
    public boolean nux;
    /** The welcome gift was taken, or refused for good. */
    public boolean nuxReward;
    /** The tour step the player is sent next. */
    public int nuxStep = 1;
    /** A tour step was sent in this session and the client has not moved on from the last one. */
    private boolean nuxStepShown;

    public int mutedCount = 0;
    public boolean mutedBubbleTracker = false;
    public String changeNameChecked = "";
    public boolean allowNameChange;
    public boolean isPurchasingFurniture = false;
    public int forumPostsCount;
    public Map<Integer, List<Integer>> ltdPurchaseLog = new HashMap<>(0);
    public long lastTradeTimestamp = Emulator.getIntUnixTimestamp();
    public long lastGiftTimestamp = Emulator.getIntUnixTimestamp();
    public long lastPurchaseTimestamp = Emulator.getIntUnixTimestamp();
    public long lastFloorplanSaveTimestamp = 0;
    public int uiFlags;
    public boolean hasGottenDefaultSavedSearches;
    private UserInfo userInfo;
    private boolean allowTrade;
    private DiscordPreferences discordPreferences = DiscordPreferences.UNINITIALIZED;
    private boolean mentionsEnabled;
    private boolean massMentionsEnabled;
    private int clubExpireTimestamp;
    private int muteEndTime;
    public int maxFriends;
    public int maxRooms;
    public int lastHCPayday;
    public int hcGiftsClaimed;
    public int buildersClubBonusFurni;
    private int buildersClubPackageFurniLimit;
    public int hcMessageLastModified = Emulator.getIntUnixTimestamp();
    public Set<Subscription> subscriptions;

    private UserStats(ResultSet set, UserInfo userInfo) throws SQLException {
        this.cache = new THashMap<>(1000);
        this.achievementProgress = new HashMap<>(0);
        this.achievementCache = new HashMap<>(0);
        this.recentPurchases = new LinkedHashMap<>(0);
        this.favoriteRooms = new IntArrayList(0);
        this.ignoredUsers = new IntArrayList(0);
        this.blockedUsers = new IntArrayList(0);
        this.customWordFilter = new UserWordFilter();
        this.roomsVists = new IntArrayList(0);
        this.secretRecipes = new IntArrayList(0);
        this.calendarRewardsClaimed = new ArrayList<>();

        this.userInfo = userInfo;

        this.previousOnlineTime = set.getInt("online_time");
        this.readStatsRow(set);

        this.subscriptions =
                Emulator.getGameEnvironment().getSubscriptionManager().getSubscriptionsForUser(this.userInfo.getId());

        Connection connection = set.getStatement().getConnection();
        this.navigatorWindowSettings = this.loadNavigatorSettings(connection);
        this.loadFavoriteRooms(connection);
        this.loadSecretRecipes(connection);
        this.loadCalendarRewards(connection);
        this.loadLtdPurchaseLog(connection);
        this.loadIgnoredUsers(connection);
        this.loadBlockedUsers(connection);
        this.loadDiscordPreferences(connection);
        this.loadWordFilter(connection);
        this.loadOfferPurchases(connection);
        this.loadVisitedRooms(connection);
    }

    /** The columns of the user's stats row. */
    private void readStatsRow(ResultSet set) throws SQLException {
        this.achievementScore = set.getInt("achievement_score");
        this.respectPointsReceived = set.getInt("respects_received");
        this.respectPointsGiven = set.getInt("respects_given");
        this.petRespectPointsToGive = set.getInt("daily_pet_respect_points");
        this.respectPointsToGive = set.getInt("daily_respect_points");
        this.respectReplenishesLeft = safeColumnInt(set, "daily_respect_replenishes", 0);
        this.blockFollowing = set.getString("block_following").equals("1");
        this.blockFriendRequests = set.getString("block_friendrequests").equals("1");
        this.hideOnline = "1".equals(safeColumnString(set, "hide_online", "0"));
        this.hideProfile = "1".equals(safeColumnString(set, "hide_profile", "0"));
        this.blockRoomInvites = set.getString("block_roominvites").equals("1");
        this.preferOldChat = set.getString("old_chat").equals("1");
        this.blockCameraFollow = set.getString("block_camera_follow").equals("1");
        this.guild = set.getInt("guild_id");
        this.guilds = new ArrayList<>();
        this.tags = set.getString("tags").split(";");
        this.allowTrade = set.getString("can_trade").equals("1");
        this.mentionsEnabled = "1".equals(safeColumnString(set, "mentions_enabled", "1"));
        this.massMentionsEnabled = "1".equals(safeColumnString(set, "mass_mentions_enabled", "1"));
        this.votedRooms = new IntArrayList();
        this.clubExpireTimestamp = set.getInt("club_expire_timestamp");
        this.loginStreak = set.getInt("login_streak");
        this.rentedItemId = set.getInt("rent_space_id");
        this.rentedTimeEnd = set.getInt("rent_space_endtime");
        this.volumeSystem = set.getInt("volume_system");
        this.volumeFurni = set.getInt("volume_furni");
        this.volumeTrax = set.getInt("volume_trax");
        this.volumeSoundboard = set.getInt("volume_soundboard");
        this.volumeWired = Math.max(0, Math.min(100, safeColumnInt(set, "volume_wired", DEFAULT_VOLUME_WIRED)));
        this.chatMode = UserPreferencePackets.sanitizeChatMode(safeColumnInt(set, "chat_mode", 0));
        this.chatBubbleWidth =
                UserPreferencePackets.sanitizeChatBubbleWidth(safeColumnInt(set, "chat_bubble_width", 1));
        this.chatScrollSpeed =
                UserPreferencePackets.sanitizeChatScrollSpeed(safeColumnInt(set, "chat_scroll_speed", 1));
        this.chatFontSize = UserPreferencePackets.sanitizeChatFontSize(
                safeColumnInt(set, "chat_font_size", UserPreferencePackets.CHAT_FONT_SIZE_UNSET));
        this.onlineIndicatorPreference = UserPreferencePackets.sanitizeOnlineIndicatorPreference(
                safeColumnInt(set, "online_indicator_preference", 0));
        this.wiredWhisperDisabled = "1".equals(safeColumnString(set, "wired_whisper_disabled", "0"));
        this.wiredMenuPreferences = safeColumnString(set, "wired_menu_preferences", "");
        // The stored value never switches playtest on at login: only the checkbox and :playtest do, in a session.
        this.playTestMode = false;
        this.safetyLocked = "1".equals(safeColumnString(set, "safety_locked", "0"));
        this.modToolWindowX = safeColumnInt(set, "modtool_window_x", 0);
        this.modToolWindowY = safeColumnInt(set, "modtool_window_y", 0);
        this.modToolWindowWidth = safeColumnInt(set, "modtool_window_width", 0);
        this.modToolWindowHeight = safeColumnInt(set, "modtool_window_height", 0);
        this.chatColor = RoomChatMessageBubbles.getBubble(set.getInt("chat_color"));
        this.hofPoints = set.getInt("hof_points");
        this.blockStaffAlerts = set.getString("block_alerts").equals("1");
        this.citizenshipLevel = set.getInt("talent_track_citizenship_level");
        this.helpersLevel = set.getInt("talent_track_helpers_level");
        this.ignoreBots = set.getString("ignore_bots").equalsIgnoreCase("1");
        this.ignorePets = set.getString("ignore_pets").equalsIgnoreCase("1");
        this.nux = set.getString("nux").equals("1");
        this.nuxStep = Math.max(1, safeColumnInt(set, "nux_step", 1));
        this.nuxReward = safeColumnInt(set, "nux_reward", 0) == 1 || this.nux && this.nuxStep == 1;
        this.muteEndTime = set.getInt("mute_end_timestamp");
        this.allowNameChange = set.getString("allow_name_change").equalsIgnoreCase("1");
        this.perkTrade = set.getString("perk_trade").equalsIgnoreCase("1");
        this.forumPostsCount = set.getInt("forums_post_count");
        this.uiFlags = set.getInt("ui_flags");
        this.hasGottenDefaultSavedSearches = set.getInt("has_gotten_default_saved_searches") == 1;
        this.maxFriends = set.getInt("max_friends");
        this.maxRooms = set.getInt("max_rooms");
        this.lastHCPayday = set.getInt("last_hc_payday");
        this.hcGiftsClaimed = set.getInt("hc_gifts_claimed");
        this.buildersClubBonusFurni = set.getInt("builders_club_bonus_furni");
        this.buildersClubPackageFurniLimit = set.getInt("builders_club_furni_limit");
    }

    /** One row of a result set, read into the stats. */
    @FunctionalInterface
    private interface RowReader {
        void read(ResultSet row) throws SQLException;
    }

    /** Runs a query that takes the user id as its only parameter and reads every row it returns. */
    private void forEachUserRow(Connection connection, String sql, RowReader reader) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, this.userInfo.getId());
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    reader.read(rows);
                }
            }
        }
    }

    private UserNavigatorWindowSettings loadNavigatorSettings(Connection connection) throws SQLException {
        UserNavigatorWindowSettings settings;

        try (PreparedStatement statement =
                connection.prepareStatement("SELECT * FROM user_window_settings WHERE user_id = ? LIMIT 1")) {
            statement.setInt(1, this.userInfo.getId());
            try (ResultSet nSet = statement.executeQuery()) {
                if (nSet.next()) {
                    settings = new UserNavigatorWindowSettings(nSet);
                } else {
                    try (PreparedStatement stmt =
                            connection.prepareStatement("INSERT INTO user_window_settings (user_id) VALUES (?)")) {
                        stmt.setInt(1, this.userInfo.getId());
                        stmt.executeUpdate();
                    }

                    settings = new UserNavigatorWindowSettings(this.userInfo.getId());
                }
            }
        }

        this.forEachUserRow(
                connection,
                "SELECT * FROM users_navigator_settings WHERE user_id = ?",
                row -> settings.addDisplayMode(row.getString("caption"), new UserNavigatorPersonalDisplayMode(row)));

        return settings;
    }

    private void loadFavoriteRooms(Connection connection) throws SQLException {
        this.forEachUserRow(
                connection,
                "SELECT * FROM users_favorite_rooms WHERE user_id = ?",
                row -> this.favoriteRooms.add(row.getInt("room_id")));
    }

    private void loadSecretRecipes(Connection connection) throws SQLException {
        this.forEachUserRow(
                connection,
                "SELECT * FROM users_recipes WHERE user_id = ?",
                row -> this.secretRecipes.add(row.getInt("recipe")));
    }

    private void loadCalendarRewards(Connection connection) throws SQLException {
        this.forEachUserRow(
                connection,
                "SELECT * FROM calendar_rewards_claimed WHERE user_id = ?",
                row -> this.calendarRewardsClaimed.add(new CalendarRewardClaimed(row)));
    }

    /** The limited furni this user bought in the last day. */
    private void loadLtdPurchaseLog(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT catalog_item_id, timestamp FROM catalog_items_limited WHERE user_id = ? AND timestamp > ?")) {
            statement.setInt(1, this.userInfo.getId());
            statement.setInt(2, Emulator.getIntUnixTimestamp() - 86400);
            try (ResultSet ltdSet = statement.executeQuery()) {
                while (ltdSet.next()) {
                    this.addLtdLog(ltdSet.getInt("catalog_item_id"), ltdSet.getInt("timestamp"));
                }
            }
        }
    }

    private void loadIgnoredUsers(Connection connection) throws SQLException {
        this.forEachUserRow(
                connection,
                "SELECT target_id FROM users_ignored WHERE user_id = ?",
                row -> this.ignoredUsers.add(row.getInt(1)));
    }

    private void loadBlockedUsers(Connection connection) throws SQLException {
        this.forEachUserRow(
                connection,
                "SELECT target_id FROM users_blocked WHERE user_id = ?",
                row -> this.blockedUsers.add(row.getInt(1)));
    }

    private void loadDiscordPreferences(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT preference_version, show_habbo, share_activity, hide_in_hidden_rooms, allow_joining"
                        + " FROM users_discord_settings WHERE user_id = ?")) {
            statement.setInt(1, this.userInfo.getId());
            try (ResultSet discordSet = statement.executeQuery()) {
                if (discordSet.next()) {
                    this.discordPreferences = new DiscordPreferences(
                            discordSet.getInt("preference_version"),
                            discordSet.getString("show_habbo").equals("1"),
                            discordSet.getString("share_activity").equals("1"),
                            discordSet.getString("hide_in_hidden_rooms").equals("1"),
                            discordSet.getString("allow_joining").equals("1"));
                }
            }
        }
    }

    private void loadWordFilter(Connection connection) throws SQLException {
        this.forEachUserRow(
                connection,
                "SELECT word FROM users_wordfilter WHERE user_id = ?",
                row -> this.customWordFilter.add(row.getString(1)));
    }

    private void loadOfferPurchases(Connection connection) throws SQLException {
        this.forEachUserRow(
                connection,
                "SELECT * FROM users_target_offer_purchases WHERE user_id = ?",
                row -> this.offerCache.put(row.getInt("offer_id"), new UserOfferPurchase(row)));
    }

    private void loadVisitedRooms(Connection connection) throws SQLException {
        this.forEachUserRow(
                connection,
                "SELECT DISTINCT room_id FROM room_enter_log WHERE user_id = ?",
                row -> this.roomsVists.add(row.getInt("room_id")));
    }

    private static UserStats createNewStats(UserInfo userInfo) {
        userInfo.firstVisit = true;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement =
                        connection.prepareStatement("INSERT INTO users_settings (user_id) VALUES (?)")) {
            statement.setInt(1, userInfo.getId());
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }

        return load(userInfo);
    }

    public static UserStats load(UserInfo userInfo) {
        UserStats stats = null;
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            try (PreparedStatement statement =
                    connection.prepareStatement("SELECT * FROM users_settings WHERE user_id = ? LIMIT 1")) {
                statement.setInt(1, userInfo.getId());
                try (ResultSet set = statement.executeQuery()) {
                    set.next();
                    if (set.getRow() != 0) {
                        stats = new UserStats(set, userInfo);
                    } else {
                        stats = createNewStats(userInfo);
                    }
                }
            }

            if (stats != null) {
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT guild_id FROM guilds_members WHERE user_id = ? AND level_id < 3 LIMIT 100")) {
                    statement.setInt(1, userInfo.getId());
                    try (ResultSet set = statement.executeQuery()) {
                        while (set.next()) {
                            stats.guilds.add(set.getInt("guild_id"));
                        }
                    }
                }

                Collections.sort(stats.guilds);

                try (PreparedStatement statement =
                        connection.prepareStatement("SELECT room_id FROM room_votes WHERE user_id = ?")) {
                    statement.setInt(1, userInfo.getId());
                    try (ResultSet set = statement.executeQuery()) {
                        while (set.next()) {
                            stats.votedRooms.add(set.getInt("room_id"));
                        }
                    }
                }

                try (PreparedStatement statement =
                        connection.prepareStatement("SELECT * FROM users_achievements WHERE user_id = ?")) {
                    statement.setInt(1, userInfo.getId());
                    try (ResultSet set = statement.executeQuery()) {
                        while (set.next()) {
                            Achievement achievement = Emulator.getGameEnvironment()
                                    .getAchievementManager()
                                    .getAchievement(set.getString("achievement_name"));

                            if (achievement != null) {
                                stats.achievementProgress.put(achievement, set.getInt("progress"));
                            }
                        }
                    }
                }

                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT catalog_item_id, MAX(timestamp) AS last_ts FROM logs_shop_purchases WHERE user_id = ? AND catalog_item_id IS NOT NULL AND catalog_item_id > 0 GROUP BY catalog_item_id ORDER BY last_ts DESC LIMIT "
                                + RECENT_PURCHASES_LIMIT)) {
                    statement.setInt(1, userInfo.getId());
                    try (ResultSet set = statement.executeQuery()) {
                        List<Integer> ids = new ArrayList<>();
                        while (set.next()) {
                            ids.add(set.getInt("catalog_item_id"));
                        }

                        Collections.reverse(ids);
                        stats.recentPurchaseIds = ids;
                    }
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }

        return stats;
    }

    @Override
    public synchronized void run() {
        int timestamp = Emulator.getIntUnixTimestamp();
        int onlineTime = Math.max(0, timestamp - this.lastOnlineTime.get());

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE users_settings SET achievement_score = GREATEST(achievement_score, ?), respects_received = ?, respects_given = ?, daily_respect_points = ?, block_following = ?, block_friendrequests = ?, online_time = online_time + ?, guild_id = ?, daily_pet_respect_points = ?, club_expire_timestamp = ?, login_streak = ?, rent_space_id = ?, rent_space_endtime = ?, volume_system = ?, volume_furni = ?, volume_trax = ?, block_roominvites = ?, old_chat = ?, block_camera_follow = ?, chat_color = ?, hof_points = ?, block_alerts = ?, talent_track_citizenship_level = GREATEST(talent_track_citizenship_level, ?), talent_track_helpers_level = GREATEST(talent_track_helpers_level, ?), ignore_bots = ?, ignore_pets = ?, nux = ?, mute_end_timestamp = ?, allow_name_change = ?, perk_trade = ?, can_trade = ?, `forums_post_count` = ?, ui_flags = ?, has_gotten_default_saved_searches = ?, max_friends = ?, max_rooms = ?, last_hc_payday = ?, hc_gifts_claimed = ?, builders_club_bonus_furni = ?, hide_online = ?, volume_soundboard = ?, nux_step = ?, nux_reward = GREATEST(nux_reward, ?) WHERE user_id = ? LIMIT 1")) {
                statement.setInt(1, this.achievementScore);
                statement.setInt(2, this.respectPointsReceived);
                statement.setInt(3, this.respectPointsGiven);
                statement.setInt(4, this.respectPointsToGive);
                statement.setString(5, this.blockFollowing ? "1" : "0");
                statement.setString(6, this.blockFriendRequests ? "1" : "0");
                statement.setInt(7, onlineTime);
                statement.setInt(8, this.guild);
                statement.setInt(9, this.petRespectPointsToGive);
                statement.setInt(10, this.clubExpireTimestamp);
                statement.setInt(11, this.loginStreak);
                statement.setInt(12, this.rentedItemId);
                statement.setInt(13, this.rentedTimeEnd);
                statement.setInt(14, this.volumeSystem);
                statement.setInt(15, this.volumeFurni);
                statement.setInt(16, this.volumeTrax);
                statement.setString(17, this.blockRoomInvites ? "1" : "0");
                statement.setString(18, this.preferOldChat ? "1" : "0");
                statement.setString(19, this.blockCameraFollow ? "1" : "0");
                statement.setInt(20, this.chatColor.getType());
                statement.setInt(21, this.hofPoints);
                statement.setString(22, this.blockStaffAlerts ? "1" : "0");
                statement.setInt(23, this.citizenshipLevel);
                statement.setInt(24, this.helpersLevel);
                statement.setString(25, this.ignoreBots ? "1" : "0");
                statement.setString(26, this.ignorePets ? "1" : "0");
                statement.setString(27, this.nux ? "1" : "0");
                statement.setInt(28, this.muteEndTime);
                statement.setString(29, this.allowNameChange ? "1" : "0");
                statement.setString(30, this.perkTrade ? "1" : "0");
                statement.setString(31, this.allowTrade ? "1" : "0");
                statement.setInt(32, this.forumPostsCount);
                statement.setInt(33, this.uiFlags);
                statement.setInt(34, this.hasGottenDefaultSavedSearches ? 1 : 0);
                statement.setInt(35, this.maxFriends);
                statement.setInt(36, this.maxRooms);
                statement.setInt(37, this.lastHCPayday);
                statement.setInt(38, this.hcGiftsClaimed);
                statement.setInt(39, this.buildersClubBonusFurni);
                statement.setString(40, this.hideOnline ? "1" : "0");
                statement.setInt(41, this.volumeSoundboard);
                statement.setInt(42, this.unfinishedNuxStep());
                statement.setInt(43, this.nuxReward ? 1 : 0);
                statement.setInt(44, this.userInfo.getId());

                statement.executeUpdate();
                this.lastOnlineTime.set(timestamp);
            }

            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE user_window_settings SET x = ?, y = ?, width = ?, height = ?, open_searches = ? WHERE user_id = ? LIMIT 1")) {
                statement.setInt(1, this.navigatorWindowSettings.x);
                statement.setInt(2, this.navigatorWindowSettings.y);
                statement.setInt(3, this.navigatorWindowSettings.width);
                statement.setInt(4, this.navigatorWindowSettings.height);
                statement.setString(5, this.navigatorWindowSettings.openSearches ? "1" : "0");
                statement.setInt(6, this.userInfo.getId());
                statement.executeUpdate();
            }

            if (!this.offerCache.isEmpty()) {
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE users_target_offer_purchases SET state = ?, amount = ?, last_purchase = ? WHERE user_id = ? AND offer_id = ?")) {
                    for (UserOfferPurchase purchase : this.offerCache.values()) {
                        if (!purchase.needsUpdate()) continue;

                        statement.setInt(1, purchase.getState());
                        statement.setInt(2, purchase.getAmount());
                        statement.setInt(3, purchase.getLastPurchaseTimestamp());
                        statement.setInt(4, this.userInfo.getId());
                        statement.setInt(5, purchase.getOfferId());
                        statement.execute();
                    }
                }
            }

            this.navigatorWindowSettings.save(connection);
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }
    }

    /** Whether a tour step waits for the client's answer in this session. */
    public boolean isNuxStepShown() {
        return this.nuxStepShown;
    }

    /** Moves the tour on: the current step is on the player's screen, the next answer asks for the one after it. */
    public int advanceNuxStep() {
        this.nuxStepShown = true;
        return this.nuxStep++;
    }

    /** The tour is over; its gift is kept apart. */
    public void finishNuxTour() {
        this.nux = true;
        this.nuxStepShown = false;
    }

    /** A new connection has no bubble on screen: a step that was shown but not answered is sent again. */
    public void restartNuxStep() {
        this.nuxStep = this.unfinishedNuxStep();
        this.nuxStepShown = false;
    }

    private int unfinishedNuxStep() {
        return this.nuxStepShown && !this.nux ? Math.max(1, this.nuxStep - 1) : this.nuxStep;
    }

    /**
     * Takes the welcome gift, once per account: true only for the call that stored it. The database decides, so
     * neither a second packet nor a failed save can hand out another gift.
     */
    public synchronized boolean claimNuxReward() {
        if (this.nuxReward) return false;

        try (Connection connection = WiredPlatform.database().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "UPDATE users_settings SET nux_reward = 1 WHERE user_id = ? AND nux_reward = 0 LIMIT 1")) {
            statement.setInt(1, this.userInfo.getId());
            boolean claimed = statement.executeUpdate() == 1;
            this.nuxReward = true;
            return claimed;
        } catch (SQLException e) {
            LOGGER.error("Could not store the welcome gift of user {}", this.userInfo.getId(), e);
            return false;
        }
    }

    public void dispose() {
        this.run();
        this.userInfo = null;
        this.recentPurchases.clear();
    }

    public void addGuild(int guildId) {
        if (!this.guilds.contains(guildId)) {
            this.guilds.add(guildId);
        }
    }

    public void removeGuild(int guildId) {
        this.guilds.remove((Integer) guildId);
    }

    public boolean hasGuild(int guildId) {
        for (int i : this.guilds) {
            if (i == guildId) return true;
        }

        return false;
    }

    public int getOnlineMinutes(int timestamp) {
        return (int) Math.min(
                Integer.MAX_VALUE,
                ((long) this.previousOnlineTime + Math.max(0, timestamp - this.sessionStartedAt)) / 60);
    }

    public synchronized int getAchievementScore() {
        return this.achievementScore;
    }

    public synchronized void addAchievementScore(int achievementScore) {
        this.achievementScore += achievementScore;
    }

    public int getAchievementProgress(Achievement achievement) {
        if (achievement == null) {
            return 0;
        }

        synchronized (this.achievementProgress) {
            Integer progress = this.achievementProgress.get(achievement);
            return progress != null ? progress : -1;
        }
    }

    public void setProgress(Achievement achievement, int progress) {
        synchronized (this.achievementProgress) {
            this.achievementProgress.put(achievement, progress);
        }
    }

    public boolean initAchievementProgressIfAbsent(Achievement achievement) {
        synchronized (this.achievementProgress) {
            if (this.achievementProgress.containsKey(achievement)) return false;

            this.achievementProgress.put(achievement, 0);
            return true;
        }
    }

    /** Atomic read-add-write so concurrent progress sources don't lose updates. Returns the new total. */
    public int incrementProgress(Achievement achievement, int amount) {
        synchronized (this.achievementProgress) {
            Integer current = this.achievementProgress.get(achievement);
            int next = (current != null ? current : 0) + amount;
            this.achievementProgress.put(achievement, next);
            return next;
        }
    }

    public int getRentedTimeEnd() {
        return this.rentedTimeEnd;
    }

    public void setRentedTimeEnd(int rentedTimeEnd) {
        this.rentedTimeEnd = rentedTimeEnd;
    }

    public int getRentedItemId() {
        return this.rentedItemId;
    }

    public void setRentedItemId(int rentedItemId) {
        this.rentedItemId = rentedItemId;
    }

    public boolean isRentingSpace() {
        return this.rentedTimeEnd >= Emulator.getIntUnixTimestamp();
    }

    public Subscription getSubscription(String subscriptionType) {
        for (Subscription subscription : subscriptions) {
            if (subscription.getSubscriptionType().equalsIgnoreCase(subscriptionType)
                    && subscription.isActive()
                    && subscription.getRemaining() > 0) {
                return subscription;
            }
        }
        return null;
    }

    public boolean hasSubscription(String subscriptionType) {
        Subscription subscription = getSubscription(subscriptionType);
        return subscription != null;
    }

    public int getSubscriptionExpireTimestamp(String subscriptionType) {
        Subscription subscription = getSubscription(subscriptionType);

        if (subscription == null) return 0;

        return subscription.getTimestampEnd();
    }

    public Subscription createSubscription(String subscriptionType, int duration) {
        synchronized (this.userInfo.ledgerMutationLock()) {
            synchronized (this) {
                return createSubscriptionWhileCoordinated(subscriptionType, duration);
            }
        }
    }

    public Subscription removeSubscription(String subscriptionType, int duration) {
        if (duration != -1 && duration <= 0) throw new IllegalArgumentException("Duration must be positive or -1");
        synchronized (this.userInfo.ledgerMutationLock()) {
            synchronized (this) {
                Subscription subscription = getSubscription(subscriptionType);
                if (subscription != null) {
                    int remaining = Math.max(0, subscription.getRemaining());
                    subscription.addDuration(-(duration == -1 ? remaining : Math.min(duration, remaining)));
                }
                return subscription;
            }
        }
    }

    private Subscription createSubscriptionWhileCoordinated(String subscriptionType, int duration) {
        Subscription subscription = getSubscription(subscriptionType);

        if (subscription != null) {
            if (!Emulator.getPluginManager()
                    .fireEvent(new UserSubscriptionExtendedEvent(this.userInfo.getId(), subscription, duration))
                    .isCancelled()) {
                subscription.addDuration(duration);
                subscription.onExtended(duration);
            }
            return subscription;
        }

        if (!Emulator.getPluginManager()
                .fireEvent(new UserSubscriptionCreatedEvent(this.userInfo.getId(), subscriptionType, duration))
                .isCancelled()) {
            int startTimestamp = Emulator.getIntUnixTimestamp();
            duration = Math.min(duration, Subscription.maxDuration(startTimestamp));
            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                    PreparedStatement statement = connection.prepareStatement(
                            "INSERT INTO `users_subscriptions` (`user_id`, `subscription_type`, `timestamp_start`, `duration`, `active`) VALUES (?, ?, ?, ?, ?)",
                            Statement.RETURN_GENERATED_KEYS)) {
                statement.setInt(1, this.userInfo.getId());
                statement.setString(2, subscriptionType);
                statement.setInt(3, startTimestamp);
                statement.setInt(4, duration);
                statement.setInt(5, 1);
                statement.execute();
                try (ResultSet set = statement.getGeneratedKeys()) {
                    if (set.next()) {
                        Class<? extends Subscription> subClazz = Emulator.getGameEnvironment()
                                .getSubscriptionManager()
                                .getSubscriptionClass(subscriptionType);
                        try {
                            Constructor<? extends Subscription> c = subClazz.getConstructor(
                                    Integer.class,
                                    Integer.class,
                                    String.class,
                                    Integer.class,
                                    Integer.class,
                                    Boolean.class);
                            c.setAccessible(true);
                            Subscription sub = c.newInstance(
                                    set.getInt(1),
                                    this.userInfo.getId(),
                                    subscriptionType,
                                    startTimestamp,
                                    duration,
                                    true);
                            this.subscriptions.add(sub);
                            sub.onCreated();
                            return sub;
                        } catch (Exception e) {
                            LOGGER.error("Caught exception", e);
                        }
                    }
                }
            } catch (SQLException e) {
                LOGGER.error("Caught SQL exception", e);
            }
        }

        return null;
    }

    public int getClubExpireTimestamp() {
        return getSubscriptionExpireTimestamp(Subscription.CLUB);
    }

    /**
     * Moves the end of the club subscription to {@code clubExpireTimestamp}. An active club is lengthened or
     * shortened by the difference to its current end; it used to be extended by its whole length up to the new end,
     * so a day added to a club with sixty days left gave about sixty-one more.
     */
    public void setClubExpireTimestamp(int clubExpireTimestamp) {
        Subscription subscription = getSubscription(Subscription.CLUB);
        int now = Emulator.getIntUnixTimestamp();

        if (subscription == null) {
            int duration = clubExpireTimestamp - now;
            if (duration > 0) {
                createSubscription(Subscription.CLUB, duration);
            }
            return;
        }

        long delta = (long) clubExpireTimestamp - subscription.getTimestampEnd();

        if (delta > 0) {
            createSubscription(Subscription.CLUB, (int) Math.min(delta, Integer.MAX_VALUE));
        } else if (delta < 0) {
            removeSubscription(
                    Subscription.CLUB, clubExpireTimestamp <= now ? -1 : (int) Math.min(-delta, Integer.MAX_VALUE));
        }
    }

    public boolean hasActiveClub() {
        return hasSubscription(Subscription.CLUB);
    }

    public int getPastTimeAsClub() {
        int pastTimeAsHC = 0;
        for (Subscription subs : this.subscriptions) {
            if (subs.getSubscriptionType().equalsIgnoreCase(Subscription.CLUB)) {
                pastTimeAsHC += subs.getDuration() - (Math.max(subs.getRemaining(), 0));
            }
        }
        return pastTimeAsHC;
    }

    public int getTimeTillNextClubGift() {
        int pastTimeAsClub = getPastTimeAsClub();
        int totalGifts = (int) Math.ceil(pastTimeAsClub / 2678400.0);
        return (totalGifts * 2678400) - pastTimeAsClub;
    }

    public synchronized int getRemainingClubGifts() {
        int totalGifts = (int) Math.ceil(getPastTimeAsClub() / 2678400.0);
        return totalGifts - this.hcGiftsClaimed;
    }

    /** Spends one club gift claim if one is left; the check and the increment happen under one lock. */
    public synchronized boolean tryClaimClubGift() {
        if (this.getRemainingClubGifts() < 1) return false;
        this.hcGiftsClaimed++;
        return true;
    }

    /** Hands back a claim taken by {@link #tryClaimClubGift()} when no gift could be created. */
    public synchronized void refundClubGift() {
        if (this.hcGiftsClaimed > 0) this.hcGiftsClaimed--;
    }

    public int getBuildersClubBonusFurni() {
        return this.buildersClubBonusFurni;
    }

    /** The highest furni limit a bought Builders Club membership package gave; 0 when none was bought. */
    public int getBuildersClubPackageFurniLimit() {
        return this.buildersClubPackageFurniLimit;
    }

    /** Raises the package furni limit; returns false when the current one is already as high. */
    public boolean raiseBuildersClubPackageFurniLimit(int limit) {
        if (limit <= this.buildersClubPackageFurniLimit) {
            return false;
        }

        this.buildersClubPackageFurniLimit = limit;
        return true;
    }

    /**
     * Puts the package furni limit back to {@code previous} when it is still the {@code raised} one: the purchase that
     * raised it failed. A limit raised again since then is kept.
     *
     * @return true when the limit was put back
     */
    public synchronized boolean restoreBuildersClubPackageFurniLimit(int raised, int previous) {
        if (this.buildersClubPackageFurniLimit != raised || previous >= raised) {
            return false;
        }

        this.buildersClubPackageFurniLimit = previous;
        return true;
    }

    public void addBuildersClubBonusFurni(int amount) {
        if (amount <= 0) {
            return;
        }

        this.buildersClubBonusFurni += amount;
    }

    public Map<Achievement, Integer> getAchievementProgress() {
        return this.achievementProgress;
    }

    public Map<Achievement, Integer> getAchievementCache() {
        return this.achievementCache;
    }

    public void addPurchase(CatalogItem item) {
        if (item == null) return;

        synchronized (this.recentPurchases) {
            // Re-insert so the item moves to the tail (most recent), and cap the list by
            // dropping the oldest entries from the head.
            this.recentPurchases.remove(item.getId());
            this.recentPurchases.put(item.getId(), item);

            while (this.recentPurchases.size() > RECENT_PURCHASES_LIMIT) {
                Iterator<Integer> iterator = this.recentPurchases.keySet().iterator();
                if (!iterator.hasNext()) break;
                iterator.next();
                iterator.remove();
            }
        }
    }

    public Map<Integer, CatalogItem> getRecentPurchases() {
        return this.recentPurchases;
    }

    public boolean isRecentPurchasesInitialized() {
        return this.recentPurchasesInitialized;
    }

    // The persisted purchase ids loaded at login, oldest-first (null once initialised).
    public List<Integer> getRecentPurchaseIds() {
        return this.recentPurchaseIds;
    }

    // Seed the recent-purchases map from the login history (oldest-first CatalogItems the
    // CatalogManager resolved). Any purchases already recorded this session are newer than the
    // history, so they are re-applied on top. Idempotent — the first caller wins.
    public void initRecentPurchases(List<CatalogItem> history) {
        synchronized (this.recentPurchases) {
            if (this.recentPurchasesInitialized) return;
            this.recentPurchasesInitialized = true;
            this.recentPurchaseIds = null;

            if (history == null || history.isEmpty()) return;

            List<CatalogItem> session = new ArrayList<>(this.recentPurchases.values());
            this.recentPurchases.clear();

            for (CatalogItem item : history) addPurchase(item);
            for (CatalogItem item : session) addPurchase(item);
        }
    }

    // Thread-safe single lookup for the "buy again" flow. The recent-purchases map is mutated
    // under its own monitor by addPurchase (and snapshotted the same way by the page composer),
    // so reads that can race those writes must take the same lock rather than touching the
    // non-thread-safe LinkedHashMap directly.
    public CatalogItem getRecentPurchase(int itemId) {
        synchronized (this.recentPurchases) {
            return this.recentPurchases.get(itemId);
        }
    }

    public void disposeRecentPurchases() {
        synchronized (this.recentPurchases) {
            this.recentPurchases.clear();
        }
    }

    public boolean addFavoriteRoom(int roomId) {
        if (this.favoriteRooms.contains(roomId)) return false;

        if (RankLimits.favouriteRooms(this.userInfo != null ? this.userInfo.getRank() : null)
                <= this.favoriteRooms.size()) return false;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO users_favorite_rooms (user_id, room_id) VALUES (?, ?)")) {
            statement.setInt(1, this.userInfo.getId());
            statement.setInt(2, roomId);
            statement.execute();
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }

        this.favoriteRooms.add(roomId);
        return true;
    }

    public void removeFavoriteRoom(int roomId) {
        int index = this.favoriteRooms.indexOf(roomId);
        if (index >= 0) {
            this.favoriteRooms.removeInt(index);
            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                    PreparedStatement statement = connection.prepareStatement(
                            "DELETE FROM users_favorite_rooms WHERE user_id = ? AND room_id = ? LIMIT 1")) {
                statement.setInt(1, this.userInfo.getId());
                statement.setInt(2, roomId);
                statement.execute();
            } catch (SQLException e) {
                LOGGER.error("Caught SQL exception", e);
            }
        }
    }

    public boolean hasFavoriteRoom(int roomId) {
        return this.favoriteRooms.contains(roomId);
    }

    public boolean visitedRoom(int roomId) {
        return this.roomsVists.contains(roomId);
    }

    public void addVisitRoom(int roomId) {
        this.roomsVists.add(roomId);
    }

    public IntArrayList getFavoriteRooms() {
        return this.favoriteRooms;
    }

    public boolean hasRecipe(int id) {
        return this.secretRecipes.contains(id);
    }

    public boolean addRecipe(int id) {
        if (this.secretRecipes.contains(id)) return false;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement =
                        connection.prepareStatement("INSERT INTO users_recipes (user_id, recipe) VALUES (?, ?)")) {
            statement.setInt(1, this.userInfo.getId());
            statement.setInt(2, id);
            statement.execute();
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }

        this.secretRecipes.add(id);
        return true;
    }

    public int talentTrackLevel(TalentTrackType type) {
        if (type == TalentTrackType.CITIZENSHIP) return this.citizenshipLevel;
        else if (type == TalentTrackType.HELPER) return this.helpersLevel;

        return -1;
    }

    public void setTalentLevel(TalentTrackType type, int level) {
        if (type == TalentTrackType.CITIZENSHIP) this.citizenshipLevel = level;
        else if (type == TalentTrackType.HELPER) this.helpersLevel = level;
    }

    public int getMuteEndTime() {
        return this.muteEndTime;
    }

    public int addMuteTime(int seconds) {
        this.mutedBubbleTracker = true;
        this.muteEndTime = extendMuteEnd(this.muteEndTime, Emulator.getIntUnixTimestamp(), seconds);

        return this.remainingMuteTime();
    }

    public int remainingMuteTime() {
        return remainingMuteSeconds(this.muteEndTime, Emulator.getIntUnixTimestamp());
    }

    /**
     * Extends a mute from now (or from the running mute's end) in long maths, clamped to the int column:
     * a long mute such as Integer.MAX_VALUE seconds used to overflow into the past and mute nobody.
     */
    static int extendMuteEnd(int muteEndTime, int now, int seconds) {
        long end = Math.max((long) muteEndTime, (long) now) + Math.max(0L, (long) seconds);
        return (int) Math.min(end, Integer.MAX_VALUE);
    }

    static int remainingMuteSeconds(int muteEndTime, int now) {
        return (int) Math.max(0L, (long) muteEndTime - (long) now);
    }

    public boolean allowTalk() {
        return this.remainingMuteTime() == 0;
    }

    /** Console messages have their own flood window, apart from room chat's lastChat. */
    public boolean consoleMessageFlooded(long nowMillis) {
        return this.consoleThrottle.flooded(nowMillis);
    }

    public void unMute() {
        this.muteEndTime = 0;
        this.mutedBubbleTracker = false;
    }

    // The LTD log is written by the buyer's purchase and pruned by the cleaner thread: both go through this object's
    // monitor. The cleaner used to rebuild the map and assign it, losing a purchase logged in between, so the daily
    // limit could be passed.
    public void addLtdLog(int catalogItemId, int timestamp) {
        synchronized (this) {
            this.ltdPurchaseLog
                    .computeIfAbsent(catalogItemId, _ -> new ArrayList<>(1))
                    .add(timestamp);
        }
    }

    public int totalLtds() {
        synchronized (this) {
            int total = 0;
            for (Map.Entry<Integer, List<Integer>> entry : this.ltdPurchaseLog.entrySet()) {
                total += entry.getValue().size();
            }

            return total;
        }
    }

    public int totalLtds(int catalogItemId) {
        synchronized (this) {
            List<Integer> purchases = this.ltdPurchaseLog.get(catalogItemId);
            return purchases == null ? 0 : purchases.size();
        }
    }

    /** Drops the LTD purchases older than {@code windowSeconds}, in place. */
    public void pruneLtdLog(int now, int windowSeconds) {
        synchronized (this) {
            this.ltdPurchaseLog.values().forEach(times -> times.removeIf(time -> now - time > windowSeconds));
            this.ltdPurchaseLog.values().removeIf(List::isEmpty);
        }
    }

    public boolean ignoreUser(GameClient gameClient, int userId) {
        final User target = Emulator.getGameEnvironment().getUserManager().getUser(userId);

        // The target may be offline: an ignore is stored by id, and only somebody who is connected
        // can be checked against the unignorable permission.
        if (target != null
                && !Emulator.getConfig().getBoolean("hotel.allow.ignore.staffs")
                && target.hasPermission(Permission.ACC_UNIGNORABLE)) {
            gameClient
                    .getUser()
                    .whisper(
                            Emulator.getTexts().getValue("generic.error.ignore_higher_rank"),
                            RoomChatMessageBubbles.ALERT);
            return false;
        }

        if (!this.userIgnored(userId)) {
            if (this.ignoreListFull()) this.unignoreUser(this.ignoredUsers.getInt(0));

            this.ignoredUsers.add(userId);

            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                    PreparedStatement statement = connection.prepareStatement(
                            "INSERT INTO users_ignored (user_id, target_id) VALUES (?, ?)")) {
                statement.setInt(1, this.userInfo.getId());
                statement.setInt(2, userId);
                statement.execute();
            } catch (SQLException e) {
                LOGGER.error("Caught SQL exception", e);
            }
        }

        return true;
    }

    /** Whether the next ignored user takes the place of the one ignored first, as in the official client. */
    public boolean ignoreListFull() {
        return this.ignoredUsers.size() >= MAX_IGNORED_USERS;
    }

    /** The ids of the users this user ignores, in the order they were ignored. */
    public List<Integer> getIgnoredUsers() {
        return List.copyOf(this.ignoredUsers);
    }

    public void unignoreUser(int userId) {
        if (this.userIgnored(userId)) {
            this.ignoredUsers.rem(userId);

            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                    PreparedStatement statement = connection.prepareStatement(
                            "DELETE FROM users_ignored WHERE user_id = ? AND target_id = ?")) {
                statement.setInt(1, this.userInfo.getId());
                statement.setInt(2, userId);
                statement.execute();
            } catch (SQLException e) {
                LOGGER.error("Caught SQL exception", e);
            }
        }
    }

    public UserWordFilter getCustomWordFilter() {
        return this.customWordFilter;
    }

    /** Adds a word to the personal word filter; false when it was already listed or unusable. */
    public boolean addCustomFilterWord(String word) {
        if (!this.customWordFilter.add(word)) {
            return false;
        }

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT IGNORE INTO users_wordfilter (user_id, word) VALUES (?, ?)")) {
            statement.setInt(1, this.userInfo.getId());
            statement.setString(2, UserWordFilter.normalize(word));
            statement.execute();
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }

        return true;
    }

    /** Removes a word from the personal word filter; false when it was not listed. */
    public boolean removeCustomFilterWord(String word) {
        if (!this.customWordFilter.remove(word)) {
            return false;
        }

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement =
                        connection.prepareStatement("DELETE FROM users_wordfilter WHERE user_id = ? AND word = ?")) {
            statement.setInt(1, this.userInfo.getId());
            statement.setString(2, UserWordFilter.normalize(word));
            statement.execute();
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }

        return true;
    }

    public boolean userIgnored(int userId) {
        return this.ignoredUsers.contains(userId);
    }

    /**
     * Official BlockedUsersManager: a block hides the other player's chat and draws them as a
     * blocked avatar. The list is separate from the ignore list and is keyed by user id.
     */
    public IntArrayList getBlockedUsers() {
        return this.blockedUsers;
    }

    public boolean userBlocked(int userId) {
        return this.blockedUsers.contains(userId);
    }

    public boolean blockUser(int userId) {
        if (userId <= 0
                || userId == this.userInfo.getId()
                || this.userBlocked(userId)
                || this.blockedUsers.size() >= MAX_BLOCKED_USERS) {
            return false;
        }

        this.blockedUsers.add(userId);

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT IGNORE INTO users_blocked (user_id, target_id) VALUES (?, ?)")) {
            statement.setInt(1, this.userInfo.getId());
            statement.setInt(2, userId);
            statement.execute();
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }

        return true;
    }

    public boolean unblockUser(int userId) {
        if (!this.userBlocked(userId)) {
            return false;
        }

        this.blockedUsers.rem(userId);

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement =
                        connection.prepareStatement("DELETE FROM users_blocked WHERE user_id = ? AND target_id = ?")) {
            statement.setInt(1, this.userInfo.getId());
            statement.setInt(2, userId);
            statement.execute();
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }

        return true;
    }

    public DiscordPreferences getDiscordPreferences() {
        return this.discordPreferences;
    }

    /** Official DiscordSettingsController.updatePreferences: the whole set is replaced. */
    public void setDiscordPreferences(DiscordPreferences preferences) {
        if (preferences == null) {
            return;
        }

        this.discordPreferences = preferences;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO users_discord_settings (user_id, preference_version, show_habbo, share_activity,"
                                + " hide_in_hidden_rooms, allow_joining) VALUES (?, ?, ?, ?, ?, ?)"
                                + " ON DUPLICATE KEY UPDATE preference_version = VALUES(preference_version),"
                                + " show_habbo = VALUES(show_habbo), share_activity = VALUES(share_activity),"
                                + " hide_in_hidden_rooms = VALUES(hide_in_hidden_rooms),"
                                + " allow_joining = VALUES(allow_joining)")) {
            statement.setInt(1, this.userInfo.getId());
            statement.setInt(2, preferences.getVersion());
            statement.setString(3, preferences.isShowUser() ? "1" : "0");
            statement.setString(4, preferences.isShareActivity() ? "1" : "0");
            statement.setString(5, preferences.isHideInHiddenRooms() ? "1" : "0");
            statement.setString(6, preferences.isAllowJoining() ? "1" : "0");
            statement.execute();
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }
    }

    /**
     * Official SessionDataManager.replenishRespect(): spends one replenish and puts the daily
     * respects back to the configured maximum. False when there is nothing left to spend.
     */
    public synchronized boolean replenishRespect(int maxRespectPerDay) {
        if (this.respectReplenishesLeft <= 0) {
            return false;
        }

        this.respectReplenishesLeft--;
        this.respectPointsToGive = maxRespectPerDay;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "UPDATE users_settings SET daily_respect_replenishes = ?, daily_respect_points = ?"
                                + " WHERE user_id = ? LIMIT 1")) {
            statement.setInt(1, this.respectReplenishesLeft);
            statement.setInt(2, this.respectPointsToGive);
            statement.setInt(3, this.userInfo.getId());
            statement.execute();
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }

        return true;
    }

    /**
     * Locked out of trading by the hotel (a sanction or a staff decision). This is the lock alone: the
     * trading pass a new player has yet to earn is a different matter and does not count here.
     */
    public boolean isTradeLocked() {
        return !this.allowTrade;
    }

    public boolean allowTrade() {
        if (AchievementManager.TALENTTRACK_ENABLED && RoomTrade.TRADING_REQUIRES_PERK)
            return this.perkTrade && this.allowTrade;
        else return this.allowTrade;
    }

    public boolean mentionsEnabled() {
        return this.mentionsEnabled;
    }

    public boolean massMentionsEnabled() {
        return this.massMentionsEnabled;
    }

    /** Hides the extended profile from everybody but its owner (the official isHidden flag). */
    public void setProfileHidden(boolean hidden) {
        this.hideProfile = hidden;
        persistFlag("hide_profile", hidden);
    }

    public void setMentionsEnabled(boolean enabled) {
        this.mentionsEnabled = enabled;
        persistFlag("mentions_enabled", enabled);
    }

    public void setMassMentionsEnabled(boolean enabled) {
        this.massMentionsEnabled = enabled;
        persistFlag("mass_mentions_enabled", enabled);
    }

    public void setGamePrivacy(boolean hideOnline, boolean blockFollowing, boolean blockFriendRequests) {
        this.hideOnline = hideOnline;
        this.blockFollowing = blockFollowing;
        this.blockFriendRequests = blockFriendRequests;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "UPDATE users_settings SET hide_online = ?, block_following = ?, block_friendrequests = ? WHERE user_id = ? LIMIT 1")) {
            statement.setString(1, hideOnline ? "1" : "0");
            statement.setString(2, blockFollowing ? "1" : "0");
            statement.setString(3, blockFriendRequests ? "1" : "0");
            statement.setInt(4, this.userInfo.getId());
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Failed to persist game privacy for user {}", this.userInfo.getId(), e);
        }
    }

    private static final Set<String> PERSIST_FLAG_COLUMNS = Set.of(
            "mentions_enabled",
            "mass_mentions_enabled",
            "wired_whisper_disabled",
            "safety_locked",
            "hide_profile",
            "wired_menu_preferences");

    private void persistFlag(String column, boolean enabled) {
        persistText(column, enabled ? "1" : "0");
    }

    /** One allow-listed users_settings text column (the flags are '0'/'1' texts). */
    private void persistText(String column, String value) {
        if (!PERSIST_FLAG_COLUMNS.contains(column)) {
            LOGGER.error("Refusing to persist unknown users_settings column '{}'", column);
            return;
        }

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "UPDATE users_settings SET `" + column + "` = ? WHERE user_id = ? LIMIT 1")) {
            statement.setString(1, value);
            statement.setInt(2, this.userInfo.getId());
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Failed to persist users_settings.{} for user {}", column, this.userInfo.getId(), e);
        }
    }

    private static int safeColumnInt(ResultSet set, String column, int defaultValue) {
        try {
            return set.getInt(column);
        } catch (SQLException _) {
            return defaultValue;
        }
    }

    /** Official SetChatPreferences: values are already sanitized by UserPreferencePackets. */
    public void setChatPreferences(int chatMode, int chatBubbleWidth, int chatScrollSpeed) {
        this.chatMode = chatMode;
        this.chatBubbleWidth = chatBubbleWidth;
        this.chatScrollSpeed = chatScrollSpeed;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "UPDATE users_settings SET chat_mode = ?, chat_bubble_width = ?, chat_scroll_speed = ? WHERE user_id = ? LIMIT 1")) {
            statement.setInt(1, chatMode);
            statement.setInt(2, chatBubbleWidth);
            statement.setInt(3, chatScrollSpeed);
            statement.setInt(4, this.userInfo.getId());
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Failed to persist chat preferences for user {}", this.userInfo.getId(), e);
        }
    }

    public void setOnlineIndicatorPreference(int preference) {
        this.onlineIndicatorPreference = preference;
        persistInt("online_indicator_preference", preference);
    }

    public void setWiredWhisperDisabled(boolean disabled) {
        this.wiredWhisperDisabled = disabled;
        persistFlag("wired_whisper_disabled", disabled);
    }

    /** The official wired menu preferences, already encoded and sanitized. */
    public void setWiredMenuPreferences(String encoded) {
        this.wiredMenuPreferences = encoded == null ? "" : encoded;
        this.playTestMode = UserPreferencePackets.isPlayTestModeStored(this.wiredMenuPreferences);
        persistText("wired_menu_preferences", this.wiredMenuPreferences);
    }

    /**
     * AIR playtest mode (wired menu preference): while it is on the room treats this user as a
     * visitor without rights for moving, picking up and using furni ({@code RoomPlayTestSupport}).
     */
    public boolean isPlayTestMode() {
        return this.playTestMode;
    }

    /** Official account safety lock: locking is what raises the toolbar badge. */
    public void setSafetyLocked(boolean locked) {
        this.safetyLocked = locked;
        persistFlag("safety_locked", locked);
    }

    /** Official ModToolPreferences (31): remember where the moderator left the issue handler. */
    public void setModToolWindow(int x, int y, int width, int height) {
        this.modToolWindowX = x;
        this.modToolWindowY = y;
        this.modToolWindowWidth = width;
        this.modToolWindowHeight = height;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "UPDATE users_settings SET modtool_window_x = ?, modtool_window_y = ?, modtool_window_width = ?, modtool_window_height = ? WHERE user_id = ? LIMIT 1")) {
            statement.setInt(1, x);
            statement.setInt(2, y);
            statement.setInt(3, width);
            statement.setInt(4, height);
            statement.setInt(5, this.userInfo.getId());
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Failed to persist mod tool window for user {}", this.userInfo.getId(), e);
        }
    }

    /** The WIRED volume of a player who never set it. */
    public static final int DEFAULT_VOLUME_WIRED = 100;

    /** Keeps and stores the WIRED volume (0-100). */
    public void saveVolumeWired(int volume) {
        int clamped = Math.max(0, Math.min(100, volume));
        if (clamped == this.volumeWired) return;
        this.volumeWired = clamped;
        persistInt("volume_wired", clamped);
    }

    /** Keeps and stores the chat text size; an unknown size changes nothing. */
    public void saveChatFontSize(int size) {
        int sanitized = UserPreferencePackets.sanitizeChatFontSize(size);
        if (sanitized == UserPreferencePackets.CHAT_FONT_SIZE_UNSET || sanitized == this.chatFontSize) return;
        this.chatFontSize = sanitized;
        persistInt("chat_font_size", sanitized);
    }

    private static final Set<String> PERSIST_INT_COLUMNS =
            Set.of("chat_font_size", "online_indicator_preference", "volume_wired");

    private void persistInt(String column, int value) {
        if (!PERSIST_INT_COLUMNS.contains(column)) {
            LOGGER.error("Refusing to persist unknown users_settings column '{}'", column);
            return;
        }

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "UPDATE users_settings SET `" + column + "` = ? WHERE user_id = ? LIMIT 1")) {
            statement.setInt(1, value);
            statement.setInt(2, this.userInfo.getId());
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Failed to persist users_settings.{} for user {}", column, this.userInfo.getId(), e);
        }
    }

    private static String safeColumnString(ResultSet set, String column, String defaultValue) {
        try {
            String value = set.getString(column);
            return value == null ? defaultValue : value;
        } catch (SQLException _) {
            return defaultValue;
        }
    }

    public void setAllowTrade(boolean allowTrade) {
        this.allowTrade = allowTrade;
    }

    public UserOfferPurchase getUserOfferPurchase(int offerId) {
        return this.offerCache.get(offerId);
    }

    public void addUserOfferPurchase(UserOfferPurchase offerPurchase) {
        this.offerCache.put(offerPurchase.getOfferId(), offerPurchase);
    }

    /** True if the user has the given profile tag (case-insensitive). */
    public boolean hasTag(String tag) {
        if (tag == null || tag.isEmpty() || this.tags == null) {
            return false;
        }

        for (String existing : this.tags) {
            if (existing != null && existing.equalsIgnoreCase(tag)) {
                return true;
            }
        }

        return false;
    }

    /** Adds a profile tag (if absent) and persists it. Returns true if the tag set changed. */
    public boolean addTag(String tag) {
        if (tag == null) {
            return false;
        }

        String trimmed = tag.trim();
        if (trimmed.isEmpty() || this.hasTag(trimmed)) {
            return false;
        }

        java.util.List<String> list = new java.util.ArrayList<>();
        if (this.tags != null) {
            for (String existing : this.tags) {
                if (existing != null && !existing.isEmpty()) {
                    list.add(existing);
                }
            }
        }
        list.add(trimmed);
        this.tags = list.toArray(new String[0]);
        this.persistTags();
        return true;
    }

    /** Removes a profile tag (if present) and persists it. Returns true if the tag set changed. */
    public boolean removeTag(String tag) {
        if (tag == null || this.tags == null) {
            return false;
        }

        String trimmed = tag.trim();
        java.util.List<String> list = new java.util.ArrayList<>();
        boolean removed = false;
        for (String existing : this.tags) {
            if (existing == null || existing.isEmpty()) {
                continue;
            }
            if (existing.equalsIgnoreCase(trimmed)) {
                removed = true;
                continue;
            }
            list.add(existing);
        }

        if (!removed) {
            return false;
        }

        this.tags = list.toArray(new String[0]);
        this.persistTags();
        return true;
    }

    private void persistTags() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement =
                        connection.prepareStatement("UPDATE users_settings SET `tags` = ? WHERE user_id = ? LIMIT 1")) {
            statement.setString(1, this.tags == null ? "" : String.join(";", this.tags));
            statement.setInt(2, this.userInfo.getId());
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Failed to persist users_settings.tags for user {}", this.userInfo.getId(), e);
        }
    }
}
