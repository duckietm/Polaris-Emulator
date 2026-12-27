package polaris.messages.outgoing.events.calendar;

import polaris.hotel.campaign.calendar.CalendarManager;
import polaris.hotel.campaign.calendar.CalendarRewardObject;
import polaris.hotel.users.User;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

public class AdventCalendarProductComposer extends MessageComposer {
    public final boolean visible;
    public final CalendarRewardObject rewardObject;
    public final User user;

    public AdventCalendarProductComposer(boolean visible, CalendarRewardObject rewardObject, User user) {
        this.visible = visible;
        this.rewardObject = rewardObject;
        this.user = user;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.AdventCalendarProductComposer);
        this.response.appendBoolean(this.visible);

        appendReward(this.response, this.rewardObject, this.user);

        return this.response;
    }

    /**
     * The reward part of the packet (product name, custom image, furni classname) and, after it, the Octane extension
     * with what the reward holds. Also written per opened day by {@link AdventCalendarDataComposer}. Without a reward (a
     * refused door) every field is empty.
     */
    public static void appendReward(ServerMessage response, CalendarRewardObject reward, User user) {
        double pixelModifier = user != null && user.getUserStats().hasActiveClub() ? CalendarManager.HC_MODIFIER : 1.0;
        response.appendString(reward == null ? "" : productName(reward, pixelModifier));
        response.appendString(reward == null ? "" : reward.getCustomImage());
        response.appendString(
                reward == null || reward.getItem() == null
                        ? ""
                        : reward.getItem().getName());
        // Octane extension, read only when present: what the reward holds, so the opened box can show its picture
        // for a badge, a subscription or a currency as well as for a furni.
        response.appendString(reward == null || reward.getBadge() == null ? "" : reward.getBadge());
        response.appendInt(reward == null ? 0 : reward.getCredits());
        response.appendInt(reward == null ? 0 : (int) (reward.getPixels() * (pixelModifier)));
        response.appendInt(reward == null ? 0 : reward.getPoints());
        response.appendInt(reward == null ? 0 : reward.getPointsType());
        response.appendString(
                reward == null || reward.getSubscriptionType() == null ? "" : reward.getSubscriptionType());
        response.appendInt(reward == null ? 0 : reward.getSubscriptionDays());
    }

    private static String productName(CalendarRewardObject reward, double pixelModifier) {
        String productName = reward.getProductName()
                .replace("%credits%", String.valueOf(reward.getCredits()))
                .replace("%pixels%", String.valueOf((int) (reward.getPixels() * (pixelModifier))))
                .replace("%points%", String.valueOf(reward.getPoints()))
                .replace("%points_type%", String.valueOf(reward.getPointsType()))
                .replace("%badge%", reward.getBadge());
        if (reward.getSubscriptionType() != null) {
            productName = productName
                    .replace("%subscription_type%", reward.getSubscriptionType())
                    .replace("%subscription_days%", String.valueOf(reward.getSubscriptionDays()));
        }
        if (reward.getItem() != null) {
            productName = productName.replace("%item%", reward.getItem().getName());
        }
        return productName;
    }

    public boolean isVisible() {
        return visible;
    }

    public CalendarRewardObject getRewardObject() {
        return rewardObject;
    }

    public User getUser() {
        return user;
    }
}
