package polaris.hotel.commands;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.hotel.items.GiftCurrency;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemManager;
import polaris.hotel.items.interactions.InteractionGift;
import polaris.hotel.users.UserItem;

/**
 * Gifts sent by the gift commands. The content was created first and the wrapper picked afterwards: with no gift
 * wrapper configured nextInt(0) threw, with a wrapper id that is no furni createGift failed, and in both cases the
 * content stayed behind as an orphan row; inside :massgift the exception also ended the loop, in silence.
 */
final class CommandGifts {
    private static final Logger LOGGER = LoggerFactory.getLogger(CommandGifts.class);

    private CommandGifts() {}

    /** A gift wrapper that exists, picked at random, or null when the hotel has none. */
    static Item pickWrapper(Map<Integer, Integer> giftFurniture, ItemManager items, Random random) {
        if (giftFurniture == null || giftFurniture.isEmpty()) return null;

        List<Integer> ids = new ArrayList<>(giftFurniture.values());
        int start = random.nextInt(ids.size());

        for (int i = 0; i < ids.size(); i++) {
            Integer id = ids.get((start + i) % ids.size());
            Item wrapper = id == null ? null : items.getItem(id);

            if (wrapper != null) return wrapper;
        }

        return null;
    }

    /**
     * Creates the content and the gift that holds it; when the gift cannot be made the content is removed again, so
     * no content is left behind. True when the gift was delivered.
     */
    static boolean send(ItemManager items, Item content, Item wrapper, String username, String message) {
        if (content == null || wrapper == null) return false;

        UserItem item = null;
        try {
            item = items.createGiftContent(ItemManager.GIFT_CONTENT_OWNER, content, 0, 0, "");

            if (item == null) return false;

            // A gift given by a staff command is from the hotel: trusted.
            String extraData = "1\t" + item.getId() + "\t0\t0\t0\t" + message + "\t0\t0"
                    + InteractionGift.trustedSenderField(true);

            if (items.createGift(username, wrapper, extraData, 0, 0) != null) return true;
        } catch (RuntimeException e) {
            LOGGER.error("Could not send a command gift to {}", username, e);
        }

        if (item != null) items.deleteItem(item);

        return false;
    }

    /** Sends a gift that holds currency instead of furni. True when the gift was delivered. */
    static boolean sendCurrency(
            ItemManager items, GiftCurrency currency, Item wrapper, String username, String message) {
        if (currency == null || wrapper == null) return false;

        try {
            String clean = message == null ? "" : message.replace('\t', ' ');

            return items.createGift(username, wrapper, currency.giftData(clean), 0, 0) != null;
        } catch (RuntimeException e) {
            LOGGER.error("Could not send a currency gift to {}", username, e);
        }

        return false;
    }
}
