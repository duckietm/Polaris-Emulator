package polaris.hotel.campaign.calendar;

import java.util.ArrayList;
import java.util.Collection;
import polaris.hotel.users.User;
import polaris.messages.outgoing.events.calendar.AdventCalendarDataComposer;

/**
 * When a calendar campaign runs and what a player is told about it. Login, {@code :calendar} and the claim itself use
 * the same limits, so the window never shows a campaign whose doors the server would refuse.
 */
public final class CalendarSchedule {
    private static final int SECONDS_PER_DAY = 86400;

    private CalendarSchedule() {}

    /** Full days since the campaign started: 0 on its first day, negative before it. */
    public static int daysSinceStart(CalendarCampaign campaign, long nowSeconds) {
        return (int) Math.floorDiv(nowSeconds - campaign.getStartTimestamp(), (long) SECONDS_PER_DAY);
    }

    /** From the first day up to and including the day after the last door, the day on which that door is still open. */
    public static boolean isRunning(CalendarCampaign campaign, long nowSeconds) {
        int days = daysSinceStart(campaign, nowSeconds);
        return days >= 0 && days <= campaign.getTotalDays();
    }

    /** The doors opened in this campaign only: the packet names days, so another campaign's day 3 would count here. */
    public static ArrayList<CalendarRewardClaimed> claimsOf(
            CalendarCampaign campaign, Collection<CalendarRewardClaimed> claims) {
        ArrayList<CalendarRewardClaimed> own = new ArrayList<>();
        for (CalendarRewardClaimed claim : claims) {
            if (claim.getCampaignId() == campaign.getId()) own.add(claim);
        }
        return own;
    }

    /** The calendar as this player has it now, or null while the campaign does not run. */
    public static AdventCalendarDataComposer dataFor(CalendarCampaign campaign, User user, long nowSeconds) {
        if (campaign == null || !isRunning(campaign, nowSeconds)) return null;

        return new AdventCalendarDataComposer(
                campaign.getName(),
                campaign.getImage(),
                campaign.getTotalDays(),
                daysSinceStart(campaign, nowSeconds),
                claimsOf(campaign, user.getUserStats().calendarRewardsClaimed),
                campaign.getLockExpired(),
                campaign.getRewards(),
                user);
    }
}
