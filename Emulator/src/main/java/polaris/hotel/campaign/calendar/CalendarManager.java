package polaris.hotel.campaign.calendar;

import static java.time.temporal.ChronoUnit.DAYS;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.IntUnaryOperator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.core.ConfigurationManager;
import polaris.database.SqlQueries;
import polaris.hotel.items.Item;
import polaris.hotel.users.User;
import polaris.messages.outgoing.events.calendar.AdventCalendarProductComposer;
import polaris.messages.outgoing.generic.alerts.BubbleAlertComposer;
import polaris.plugin.events.users.calendar.UserClaimRewardEvent;

public class CalendarManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(CalendarCampaign.class);

    // Loaded into a new map and swapped in: a reload used to clear the map the calendar packets were reading.
    private static final AtomicReference<Map<Integer, CalendarCampaign>> calendarCampaigns =
            new AtomicReference<>(new ConcurrentHashMap<>());
    public static double HC_MODIFIER;

    public CalendarManager() {
        long millis = System.currentTimeMillis();
        this.reload();
        LOGGER.info("Calendar Manager -> Loaded! ({} MS)", (System.currentTimeMillis() - millis));
    }

    public void dispose() {
        calendarCampaigns.set(new ConcurrentHashMap<>());
    }

    /** Loads the campaigns into a new map and publishes it; a failed query keeps the campaigns loaded. */
    public boolean reload() {
        Map<Integer, CalendarCampaign> loaded = new ConcurrentHashMap<>();
        try {
            SqlQueries.query("SELECT * FROM calendar_campaigns WHERE enabled = 1", CalendarCampaign::new)
                    .forEach(c -> loaded.put(c.getId(), c));
        } catch (SqlQueries.DataAccessException e) {
            LOGGER.error("Caught SQL exception", e);
            return false;
        }

        try {
            SqlQueries.query(
                            "SELECT * FROM calendar_rewards",
                            rs -> Map.entry(rs.getInt("campaign_id"), new CalendarRewardObject(rs)))
                    .forEach(entry -> {
                        CalendarCampaign campaign = loaded.get(entry.getKey());
                        if (campaign != null) {
                            campaign.addReward(entry.getValue());
                        }
                    });
        } catch (SqlQueries.DataAccessException e) {
            LOGGER.error("Caught SQL exception", e);
            return false;
        }

        calendarCampaigns.set(loaded);
        HC_MODIFIER = config().getDouble("hotel.calendar.pixels.hc_modifier", 2.0);

        return true;
    }

    /**
     * lock_expired is ENUM('1','0'): a boolean is taken as the enum's index, so false (0) is no value at all and the
     * strict SQL mode refused the whole campaign. Its text value is written instead.
     */
    static void bindLockExpired(PreparedStatement statement, boolean lockExpired) throws SQLException {
        statement.setString(5, lockExpired ? "1" : "0");
    }

    public void addCampaign(CalendarCampaign campaign) {

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO calendar_campaigns ( name, image, start_timestamp, total_days, lock_expired) VALUES (?, ?, ?, ? , ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, campaign.getName());
            statement.setString(2, campaign.getImage());
            statement.setInt(3, campaign.getStartTimestamp());
            statement.setInt(4, campaign.getTotalDays());
            bindLockExpired(statement, campaign.getLockExpired());
            int affectedRows = statement.executeUpdate();

            if (affectedRows == 0) {
                throw new SQLException("Creating calendar campaign failed, no rows affected.");
            }

            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    campaign.setId(generatedKeys.getInt(1));
                } else {
                    throw new SQLException("Creating calendar campaign failed, no ID found.");
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }

        calendarCampaigns.get().put(campaign.getId(), campaign);
    }

    public boolean deleteCampaign(CalendarCampaign campaign) {
        calendarCampaigns.get().remove(campaign.getId());

        try {
            return SqlQueries.update("DELETE FROM calendar_campaigns WHERE id = ? LIMIT 1", campaign.getId()) > 0;
        } catch (SqlQueries.DataAccessException e) {
            LOGGER.error("Caught SQL exception", e);
            return false;
        }
    }

    public CalendarCampaign getCalendarCampaign(String campaignName) {
        return calendarCampaigns.get().values().stream()
                .filter(cc -> Objects.equals(cc.getName(), campaignName))
                .findFirst()
                .orElse(null);
    }

    public Map<Integer, CalendarCampaign> getCalendarCampaigns() {
        return calendarCampaigns.get();
    }

    /** The days the client can ask for: 0 .. totalDays - 1, as the calendar renders them. */
    public static boolean isDayInCampaign(CalendarCampaign campaign, int day) {
        return campaign != null && day >= 0 && day < campaign.getTotalDays();
    }

    /**
     * The reward for a claimed day ({@code day} counted from 0, as the calendar sends it): one of the rewards set for
     * that day ({@code calendar_rewards.day = day + 1}), otherwise one of the rewards without a day. When several
     * rewards qualify, {@code randomIndex} picks one (it is given the number of candidates). Null when none qualifies.
     */
    static CalendarRewardObject pickReward(
            Collection<CalendarRewardObject> rewards, int day, IntUnaryOperator randomIndex) {
        List<CalendarRewardObject> forDay = new ArrayList<>();
        List<CalendarRewardObject> anyDay = new ArrayList<>();
        for (CalendarRewardObject reward : rewards) {
            if (reward.getDay() == day + 1) forDay.add(reward);
            else if (reward.getDay() == 0) anyDay.add(reward);
        }
        List<CalendarRewardObject> candidates = forDay.isEmpty() ? anyDay : forDay;
        if (candidates.isEmpty()) return null;
        candidates.sort(Comparator.comparingInt(CalendarRewardObject::getId));
        return candidates.get(randomIndex.applyAsInt(candidates.size()));
    }

    /** One bubble for each part of an opened day's reward (see {@link CalendarRewardNotifications}). */
    private static void sendRewardBubbles(User user, CalendarRewardObject reward) {
        Item item = reward.getItem();
        int pixels = (int) (reward.getPixels() * (user.getUserStats().hasActiveClub() ? HC_MODIFIER : 1.0));
        CalendarRewardNotifications.bubbles(reward, pixels, item == null ? null : item.getName())
                .forEach(
                        bubble -> user.getClient().sendResponse(new BubbleAlertComposer(bubble.type(), bubble.keys())));
    }

    /**
     * Whether a player may open a day of this campaign: the same rule as {@code :calendar}, which shows the default
     * campaign while the calendar is on and any other campaign to staff only. The open packet names the campaign itself,
     * so without this a player could open the days of a campaign that was never shown to them.
     */
    static boolean mayOpenCampaign(
            boolean calendarEnabled, String defaultCampaign, String campaignName, boolean staff) {
        if (!calendarEnabled) return false;
        return staff || Objects.equals(defaultCampaign, campaignName);
    }

    private static ConfigurationManager config() {
        return Emulator.getConfig();
    }

    public void claimCalendarReward(User user, String campaignName, int day, boolean force) {
        CalendarCampaign campaign = calendarCampaigns.get().values().stream()
                .filter(cc -> Objects.equals(cc.getName(), campaignName))
                .findFirst()
                .orElse(null);
        if (campaign == null) return;
        ConfigurationManager config = config();
        if (!mayOpenCampaign(
                config.getBoolean("hotel.calendar.enabled"),
                config.getValue("hotel.calendar.default"),
                campaign.getName(),
                user.hasPermission("cmd_calendar_staff"))) {
            return;
        }
        // The day comes straight off the packet. A negative one makes the window
        // check (daysBetween - day >= 0) pass for every day before the campaign
        // started, and every (campaign, day) pair is distinct, so the already-claimed
        // check never fires: day = -1, -2, -3 ... is one random reward per packet.
        if (!isDayInCampaign(campaign, day)) return;
        if (user.getUserStats().calendarRewardsClaimed.stream()
                .noneMatch(claimed -> claimed.getCampaignId() == campaign.getId() && claimed.getDay() == day)) {

            CalendarRewardObject object =
                    pickReward(campaign.getRewards().values(), day, Emulator.getRandom()::nextInt);
            if (object == null) {
                LOGGER.warn(
                        "Calendar campaign '{}' has no reward for day {} and no reward without a day; nothing was given.",
                        campaign.getName(),
                        day + 1);
                return;
            }
            int daysBetween =
                    (int) DAYS.between(new Timestamp(campaign.getStartTimestamp() * 1000L).toInstant(), Instant.now());
            if (daysBetween >= 0 && daysBetween <= campaign.getTotalDays()) {
                int diff = (daysBetween - day);
                if ((((diff <= 2 || !campaign.getLockExpired()) && diff >= 0)
                        || (force && user.hasPermission("acc_calendar_force")))) {

                    if (Emulator.getPluginManager()
                            .fireEvent(new UserClaimRewardEvent(user, campaign, day, object, force))
                            .isCancelled()) {
                        return;
                    }

                    // Claim the day in the database before handing anything over: with the
                    // UNIQUE (user_id, campaign_id, day) key the insert is the claim, so a
                    // second attempt - from another session, or a row this session never
                    // loaded - gets nothing instead of a second reward.
                    try {
                        int claimed = SqlQueries.update(
                                "INSERT IGNORE INTO calendar_rewards_claimed (user_id, campaign_id, day, reward_id, timestamp) VALUES (?, ?, ?, ?, ?)",
                                user.getUserInfo().getId(),
                                campaign.getId(),
                                day,
                                object.getId(),
                                Emulator.getIntUnixTimestamp());
                        if (claimed == 0) return;
                    } catch (SqlQueries.DataAccessException e) {
                        LOGGER.error("Caught SQL exception", e);
                        return;
                    }

                    user.getUserStats()
                            .calendarRewardsClaimed
                            .add(new CalendarRewardClaimed(
                                    user.getUserInfo().getId(),
                                    campaign.getId(),
                                    day,
                                    object.getId(),
                                    new Timestamp(System.currentTimeMillis())));
                    user.getClient().sendResponse(new AdventCalendarProductComposer(true, object, user));
                    object.give(user);
                    sendRewardBubbles(user, object);
                }
            }
        }
    }
}
