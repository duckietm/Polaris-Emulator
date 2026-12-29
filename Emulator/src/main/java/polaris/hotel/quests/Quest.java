package polaris.hotel.quests;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.hotel.campaign.CampaignSchedule;

/** A quest definition, one row of `quests`. Texts: quests.&lt;campaign&gt;.&lt;code&gt;.name/.desc/.hint/.completed. */
public final class Quest {
    /** activityPointType of a credits reward, the official client maps -1 to the credits icon. */
    public static final int REWARD_CREDITS = -1;

    public static final int REWARD_DUCKETS = 0;

    private final int id;
    private final String campaignCode;
    private final String code;
    private final String chainCode;
    private final int sortOrder;
    private final QuestGoalType goalType;
    private final String goalData;
    private final int goalCount;
    private final int rewardType;
    private final int rewardAmount;
    private final String rewardBadge;
    private final boolean easy;
    private final boolean daily;
    private final int seasonalSeconds;
    private final int waitSeconds;
    private final String catalogPageName;
    private final String imageVersion;
    private final int startsAt;
    private final int endsAt;

    public Quest(
            int id,
            String campaignCode,
            String code,
            String chainCode,
            int sortOrder,
            QuestGoalType goalType,
            String goalData,
            int goalCount,
            int rewardType,
            int rewardAmount,
            String rewardBadge,
            boolean easy,
            boolean daily,
            int seasonalSeconds,
            int waitSeconds,
            String catalogPageName,
            String imageVersion) {
        this(
                id,
                campaignCode,
                code,
                chainCode,
                sortOrder,
                goalType,
                goalData,
                goalCount,
                rewardType,
                rewardAmount,
                rewardBadge,
                easy,
                daily,
                seasonalSeconds,
                waitSeconds,
                catalogPageName,
                imageVersion,
                0,
                0);
    }

    /** A quest with dates: unix seconds, 0 = no start or no end. */
    public Quest(
            int id,
            String campaignCode,
            String code,
            String chainCode,
            int sortOrder,
            QuestGoalType goalType,
            String goalData,
            int goalCount,
            int rewardType,
            int rewardAmount,
            String rewardBadge,
            boolean easy,
            boolean daily,
            int seasonalSeconds,
            int waitSeconds,
            String catalogPageName,
            String imageVersion,
            int startsAt,
            int endsAt) {
        this.id = id;
        this.campaignCode = campaignCode;
        this.code = code;
        this.chainCode = chainCode == null ? "" : chainCode;
        this.sortOrder = sortOrder;
        this.goalType = goalType;
        this.goalData = goalData == null ? "" : goalData;
        this.goalCount = Math.max(1, goalCount);
        this.rewardType = rewardType;
        this.rewardAmount = rewardAmount;
        this.rewardBadge = rewardBadge == null ? "" : rewardBadge;
        this.easy = easy;
        this.daily = daily;
        this.seasonalSeconds = seasonalSeconds;
        this.waitSeconds = waitSeconds;
        this.catalogPageName = catalogPageName == null ? "" : catalogPageName;
        this.imageVersion = imageVersion == null ? "" : imageVersion;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
    }

    public static Quest fromResultSet(ResultSet set) throws SQLException {
        return new Quest(
                set.getInt("id"),
                set.getString("campaign_code"),
                set.getString("code"),
                set.getString("chain_code"),
                set.getInt("sort_order"),
                QuestGoalType.fromCode(set.getString("goal_type")),
                set.getString("goal_data"),
                set.getInt("goal_count"),
                set.getInt("reward_type"),
                set.getInt("reward_amount"),
                set.getString("reward_badge"),
                set.getBoolean("easy"),
                set.getBoolean("daily"),
                set.getInt("seasonal_seconds"),
                set.getInt("wait_seconds"),
                set.getString("catalog_page_name"),
                set.getString("image_version"),
                set.getInt("starts_at"),
                set.getInt("ends_at"));
    }

    /** This quest with its dates limited to its campaign's; null while the campaign is switched off. */
    Quest scheduledBy(CampaignSchedule schedule) {
        CampaignSchedule.Window window = this.seasonalSeconds > 0
                ? schedule.applySeasonal(this.campaignCode, this.startsAt, this.endsAt)
                : schedule.apply(this.campaignCode, this.startsAt, this.endsAt);
        if (window == null || (window.startsAt() == this.startsAt && window.endsAt() == this.endsAt)) {
            return window == null ? null : this;
        }
        return new Quest(
                this.id,
                this.campaignCode,
                this.code,
                this.chainCode,
                this.sortOrder,
                this.goalType,
                this.goalData,
                this.goalCount,
                this.rewardType,
                this.rewardAmount,
                this.rewardBadge,
                this.easy,
                this.daily,
                this.seasonalSeconds,
                this.waitSeconds,
                this.catalogPageName,
                this.imageVersion,
                window.startsAt(),
                window.endsAt());
    }

    public int getId() {
        return this.id;
    }

    public String getCampaignCode() {
        return this.campaignCode;
    }

    public String getCode() {
        return this.code;
    }

    public String getChainCode() {
        return this.chainCode;
    }

    public int getSortOrder() {
        return this.sortOrder;
    }

    public QuestGoalType getGoalType() {
        return this.goalType;
    }

    public String getGoalData() {
        return this.goalData;
    }

    public int getGoalCount() {
        return this.goalCount;
    }

    public int getRewardType() {
        return this.rewardType;
    }

    public int getRewardAmount() {
        return this.rewardAmount;
    }

    public String getRewardBadge() {
        return this.rewardBadge;
    }

    public boolean isEasy() {
        return this.easy;
    }

    public boolean isDaily() {
        return this.daily;
    }

    public boolean isSeasonal() {
        return this.seasonalSeconds > 0;
    }

    public int getSeasonalSeconds() {
        return this.seasonalSeconds;
    }

    public int getWaitSeconds() {
        return this.waitSeconds;
    }

    public String getCatalogPageName() {
        return this.catalogPageName;
    }

    public String getImageVersion() {
        return this.imageVersion;
    }

    /** When the quest opens, unix seconds; 0 when it has no start date. */
    public int getStartsAt() {
        return this.startsAt;
    }

    /** When the quest closes, unix seconds; 0 when it has no end date. */
    public int getEndsAt() {
        return this.endsAt;
    }

    public boolean hasEnded(int now) {
        return this.endsAt > 0 && now >= this.endsAt;
    }

    /** Whether the quest can be started and shown now. */
    public boolean isOpen(int now) {
        return now >= this.startsAt && !this.hasEnded(now);
    }

    /** The official quest "type" string; the client only inspects it for the catalog link. */
    public String getTypeCode() {
        return this.goalType == QuestGoalType.PLACE_FURNI ? "PLACE_ITEM" : String.valueOf(this.goalType);
    }
}
