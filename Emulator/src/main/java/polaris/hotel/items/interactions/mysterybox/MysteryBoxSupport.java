package polaris.hotel.items.interactions.mysterybox;

import polaris.hotel.rooms.RoomChatMessageBubbles;
import polaris.hotel.users.User;
import polaris.messages.outgoing.events.mysticbox.MysticBoxCloseComposer;
import polaris.messages.outgoing.events.mysticbox.MysticBoxPrizeComposer;
import polaris.messages.outgoing.events.mysticbox.MysticBoxStartOpenComposer;

/**
 * The three things the mystery box ever says to a client: start waiting, stop waiting, here is your
 * prize. The composer names come from an older reading of these packets and are kept because plugins
 * compile against them.
 */
final class MysteryBoxSupport {
    /** AIR draws the prize by its product type: {@code s} a floor furni, {@code i} a wall furni. */
    static final String PRIZE_TYPE_FLOOR = "s";

    static final String PRIZE_TYPE_WALL = "i";

    private MysteryBoxSupport() {}

    static void sendWait(User user) {
        if (user == null || user.getClient() == null) return;

        user.getClient().sendResponse(new MysticBoxStartOpenComposer());
    }

    static void sendClose(User user) {
        if (user == null || user.getClient() == null) return;

        user.getClient().sendResponse(new MysticBoxCloseComposer());
    }

    static void tell(User user, String textKey, String fallback) {
        if (user == null || user.getClient() == null) return;

        user.whisperLocalizedOrDefault(textKey, fallback, RoomChatMessageBubbles.ALERT);
    }

    static void sendPrize(User user, MysteryBoxPrizes.Won won) {
        if (user == null || user.getClient() == null) return;

        user.getClient().sendResponse(new MysticBoxPrizeComposer(won.type(), won.classId()));
    }
}
