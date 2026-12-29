package polaris.hotel.campaign;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The hotel's campaigns ({@code campaign_schedule}): one row starts and stops the quests and the reward tracks that
 * carry its code together. A code without a row is not scheduled and changes nothing.
 */
public final class CampaignSchedule {
    /** No campaign is scheduled. */
    public static final CampaignSchedule NONE = new CampaignSchedule(Map.of());

    /** When something runs: unix seconds, 0 = no date on that side. */
    public record Window(int startsAt, int endsAt) {
        /** The part both windows share. */
        Window within(Window outer) {
            int start = Math.max(this.startsAt, outer.startsAt);
            int end = this.endsAt <= 0
                    ? outer.endsAt
                    : outer.endsAt <= 0 ? this.endsAt : Math.min(this.endsAt, outer.endsAt);
            return new Window(Math.max(0, start), Math.max(0, end));
        }
    }

    /** One campaign as stored. */
    public record Campaign(String code, boolean enabled, Window window) {}

    private final Map<String, Campaign> campaigns;

    private CampaignSchedule(Map<String, Campaign> campaigns) {
        this.campaigns = campaigns;
    }

    public static CampaignSchedule of(Iterable<Campaign> campaigns) {
        Map<String, Campaign> byCode = new HashMap<>();
        for (Campaign campaign : campaigns) {
            byCode.put(key(campaign.code()), campaign);
        }
        return new CampaignSchedule(Map.copyOf(byCode));
    }

    public static CampaignSchedule load(Connection connection) throws SQLException {
        Map<String, Campaign> byCode = new HashMap<>();
        try (PreparedStatement statement =
                        connection.prepareStatement("SELECT code, enabled, starts_at, ends_at FROM campaign_schedule");
                ResultSet set = statement.executeQuery()) {
            while (set.next()) {
                Campaign campaign = new Campaign(
                        set.getString("code"),
                        set.getBoolean("enabled"),
                        new Window(set.getInt("starts_at"), set.getInt("ends_at")));
                byCode.put(key(campaign.code()), campaign);
            }
        }
        return new CampaignSchedule(Map.copyOf(byCode));
    }

    /** The own dates of something, limited to its campaign's; null while the campaign is switched off. */
    public Window apply(String code, int startsAt, int endsAt) {
        return limit(this.campaigns.get(key(code)), startsAt, endsAt);
    }

    /**
     * As {@link #apply}, for a quest of the seasonal calendar: its campaign is named {@code <code>_<day>}, and a row
     * for {@code <code>} schedules all days. A row for the day itself goes first.
     */
    public Window applySeasonal(String code, int startsAt, int endsAt) {
        Campaign campaign = this.campaigns.get(key(code));
        if (campaign == null) {
            campaign = this.campaigns.get(key(code).replaceFirst("_\\d+$", ""));
        }
        return limit(campaign, startsAt, endsAt);
    }

    private static Window limit(Campaign campaign, int startsAt, int endsAt) {
        Window own = new Window(startsAt, endsAt);
        if (campaign == null) {
            return own;
        }
        return campaign.enabled() ? own.within(campaign.window()) : null;
    }

    private static String key(String code) {
        return code == null ? "" : code.trim().toLowerCase(Locale.ROOT);
    }
}
