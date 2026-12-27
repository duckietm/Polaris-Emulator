package polaris.messages.incoming.users;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import polaris.hotel.users.UserBadge;
import polaris.hotel.users.inventory.BadgesComponent;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.users.UserBadgesComposer;

public class UserWearBadgeEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 250;
    }

    @Override
    public void handle() throws Exception {
        java.util.Set<String> wornBefore = new java.util.HashSet<>();
        for (UserBadge worn :
                this.client.getUser().getInventory().getBadgesComponent().getWearingBadges()) {
            wornBefore.add(worn.getCode());
        }
        BadgesComponent badges = this.client.getUser().getInventory().getBadgesComponent();
        Map<UserBadge, Integer> slots = new LinkedHashMap<>();
        for (int i = 0; i < 5; i++) {
            int slot = this.packet.readInt();
            if (slot < 1 || slot > 5) return;

            String badgeId = this.packet.readString();

            if (badgeId.isEmpty()) continue;

            UserBadge badge = badges.getBadge(badgeId);
            if (badge != null && !slots.containsKey(badge) && !slots.containsValue(slot)) slots.put(badge, slot);
        }

        badges.wear(slots);
        ArrayList<UserBadge> updatedBadges = new ArrayList<>(slots.keySet());

        if (updatedBadges.stream().anyMatch(badge -> !wornBefore.contains(badge.getCode()))) {
            polaris.hotel.quests.QuestProgressEvents.progress(
                    this.client.getUser(), polaris.hotel.quests.QuestGoalType.WEAR_BADGE, 1);
        }

        if (this.client.getUser().getUserInfo().getCurrentRoom() != null) {
            this.client
                    .getUser()
                    .getUserInfo()
                    .getCurrentRoom()
                    .sendComposer(new UserBadgesComposer(
                                    updatedBadges,
                                    this.client.getUser().getUserInfo().getId())
                            .compose());
        } else {
            this.client.sendResponse(new UserBadgesComposer(
                    updatedBadges, this.client.getUser().getUserInfo().getId()));
        }
    }
}
