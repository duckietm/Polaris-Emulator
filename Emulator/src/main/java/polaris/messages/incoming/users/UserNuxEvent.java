package polaris.messages.incoming.users;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import polaris.Emulator;
import polaris.hotel.items.NewUserGift;
import polaris.hotel.users.NewIdentityPolicy;
import polaris.hotel.users.User;
import polaris.hotel.users.UserStats;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.hotelway.nux.NewUserGiftComposer;
import polaris.messages.outgoing.hotelway.nux.NuxAlertComposer;

public class UserNuxEvent extends MessageHandler {
    public static Map<Integer, String> keys = new HashMap<>() {
        {
            this.put(1, "BOTTOM_BAR_RECEPTION");
            this.put(2, "BOTTOM_BAR_NAVIGATOR");
            this.put(3, "CHAT_INPUT");
            this.put(4, "CHAT_HISTORY_BUTTON");
            this.put(5, "MEMENU_CLOTHES");
            this.put(6, "BOTTOM_BAR_CATALOGUE");
            this.put(7, "CREDITS_BUTTON");
            this.put(8, "DUCKETS_BUTTON");
            this.put(9, "DIAMONDS_BUTTON");
            this.put(10, "FRIENDS_BAR_ALL_FRIENDS");
            this.put(11, "BOTTOM_BAR_NAVIGATOR");
        }
    };

    /** Sends the tour step the player is at; after the last one the welcome gift, and then the lobby. */
    public static void handle(User user) {
        UserStats stats = user.getUserStats();

        if (!stats.nux && sendTourStep(user, stats)) return;

        stats.finishNuxTour();

        if (!stats.nuxReward && sendGiftOffer(user)) return;

        stats.nuxReward = true;
        offerLobby(user);
    }

    /** Starts or resumes the tour in a room, unless one of its steps is already on the player's screen. */
    public static void handleRoomEntry(User user) {
        UserStats stats = user.getUserStats();

        if (stats.nux || stats.isNuxStepShown()) return;
        if (!keys.containsKey(stats.nuxStep)) stats.nuxStep = 1;

        handle(user);
    }

    private static boolean sendTourStep(User user, UserStats stats) {
        if (!keys.containsKey(stats.nuxStep)) return false;

        int step = stats.advanceNuxStep();

        user.getClient()
                .sendResponse(new NuxAlertComposer("helpBubble/add/" + keys.get(step) + "/"
                        + Emulator.getTexts().getValue("nux.step." + step)));

        return true;
    }

    /** The lobby is for new players; whether the hotel has one is the client's {@code nux.lobbies.enabled}. */
    static void offerLobby(User user) {
        if (user.noobStatus() == NewIdentityPolicy.OLD_IDENTITY) return;

        user.getClient().sendResponse(new NuxAlertComposer("nux/lobbyoffer/show"));
    }

    /** The gifts a new player chooses between, as one step of options; false when there is nothing to pick. */
    private static boolean sendGiftOffer(User user) {
        if (!Emulator.getConfig().getBoolean("hotel.nux.gifts.enabled")) return false;

        List<NewUserGift> gifts = Emulator.getGameEnvironment().getItemManager().getNewUserGifts();

        if (gifts.isEmpty()) return false;

        user.getClient().sendResponse(new NewUserGiftComposer(List.of(gifts)));

        return true;
    }

    /** Official HabboNuxDialogs: 0 comes from "Verify and get gifts". */
    public static final int REASON_VERIFY = 0;

    /** Official HabboNuxDialogs: 2 comes from the "never again" confirmation. */
    public static final int REASON_NEVER_AGAIN = 2;

    @Override
    public void handle() throws Exception {
        // The official composer (2132) sends the reason; older clients send nothing, so the
        // field is read only while bytes remain.
        int reason = REASON_VERIFY;

        if (this.packet.bytesAvailable() > 0) {
            reason = this.packet.readInt();
        }

        User user = this.client.getUser();

        if (user == null) {
            return;
        }

        if (reason == REASON_NEVER_AGAIN) {
            // "Never again": the script is over for good, so no further step bubble is sent.
            user.getUserStats().finishNuxTour();
            user.getUserStats().nuxReward = true;
            return;
        }

        handle(user);
    }
}
