package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.items.GiftCurrency;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionGift;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserItem;
import polaris.hotel.users.UserManager;

public class SendGift extends RCONMessage<SendGift.SendGiftJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(SendGift.class);
    private static final int DEFAULT_MAX_MESSAGE_LENGTH = 300;

    public SendGift() {
        super(SendGiftJSON.class);
    }

    @Override
    public void handle(Gson gson, SendGiftJSON json) {
        if (json.user_id <= 0) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = Emulator.getTexts()
                    .getValue("commands.error.cmd_gift.user_not_found")
                    .replace("%username%", json.user_id + "");
            return;
        }

        // "currency": "credits" | "duckets" | "points:<type>" with an "amount" wraps currency instead of a furni.
        boolean wantsCurrency = json.currency != null && !json.currency.isBlank();
        GiftCurrency currency = wantsCurrency ? GiftCurrency.fromWord(json.currency.strip() + ":" + json.amount) : null;
        if (wantsCurrency && currency == null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "invalid currency";
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        Item baseItem = null;
        if (currency == null) {
            if (json.itemid <= 0) {
                this.status = RCONMessage.STATUS_ERROR;
                this.message = Emulator.getTexts().getValue("commands.error.cmd_gift.not_a_number");
                return;
            }

            baseItem = environment.getItemManager().getItem(json.itemid);
            if (baseItem == null) {
                this.status = RCONMessage.STATUS_ERROR;
                this.message = Emulator.getTexts()
                        .getValue("commands.error.cmd_gift.not_found")
                        .replace("%itemid%", json.itemid + "");
                return;
            }

            if (!baseItem.allowGift()) {
                this.status = RCONMessage.STATUS_ERROR;
                this.message = Emulator.getTexts()
                        .getValue("commands.error.cmd_gift.not_found")
                        .replace("%itemid%", json.itemid + "");
                return;
            }
        }

        User user = environment.getUserManager().getUser(json.user_id);
        UserInfo userInfo = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id);
        if (userInfo == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = Emulator.getTexts()
                    .getValue("commands.error.cmd_gift.user_not_found")
                    .replace("%username%", json.user_id + "");
            return;
        }

        Item giftItem = this.randomGiftItem(environment);
        if (giftItem == null) {
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "gift configuration unavailable";
            return;
        }

        // A gift sent over RCON is from the hotel: trusted. The content and the wrapper are one transaction, so a
        // failure leaves neither behind.
        String note = sanitizeGiftMessage(json.message);
        UserItem gift;
        try {
            gift = RconFurniDelivery.createGift(
                    environment.getItemManager(),
                    userInfo.getId(),
                    baseItem,
                    giftItem,
                    contentId -> giftData(currency, contentId, note));
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not send a gift over RCON", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to create gift";
            return;
        }

        if (gift == null) {
            // The web-api box limit, or a row the database refused: nothing was written.
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "gift could not be given";
            return;
        }

        this.message = Emulator.getTexts()
                .getValue("commands.succes.cmd_gift")
                .replace("%username%", userInfo.getUsername())
                .replace("%itemname%", currency != null ? currency.describe() : baseItem.getName());

        // Looked up again: a user who logged in while the gift was written gets it now; one without a connection is
        // sent nothing (before, that threw after the gift was written and the answer said it failed).
        RconFurniDelivery.deliver(environment, userInfo.getId(), List.of(gift));
    }

    /** The gift's data: the currency it holds, or the furni {@code contentId} with the hotel's trusted mark. */
    static String giftData(GiftCurrency currency, int contentId, String note) {
        return currency != null
                ? currency.giftData(note)
                : "1\t" + contentId + "\t0\t0\t0\t" + note + "\t0\t0" + InteractionGift.trustedSenderField(true);
    }

    private Item randomGiftItem(GameEnvironment environment) {
        Map<Integer, Integer> giftFurnis =
                environment.getCatalogManager().getGiftWrappingSnapshot().furniture();
        int size = giftFurnis.size();
        if (size == 0) {
            return null;
        }

        Object[] giftIds = giftFurnis.values().toArray();
        return environment.getItemManager().getItem((Integer)
                giftIds[Emulator.getRandom().nextInt(size)]);
    }

    static String sanitizeGiftMessage(String message) {
        int maxLength = Emulator.getConfig().getInt("hotel.gifts.length.max", DEFAULT_MAX_MESSAGE_LENGTH);
        if (maxLength <= 0) {
            maxLength = DEFAULT_MAX_MESSAGE_LENGTH;
        }

        if (message == null) {
            return "";
        }

        String sanitized = message.replace('\t', ' ').replace('\r', ' ').replace('\n', ' ');
        if (sanitized.length() > maxLength) {
            return sanitized.substring(0, maxLength);
        }

        return sanitized;
    }

    static class SendGiftJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** Checked in the handler: a currency gift has none. */
        public int itemid = -1;

        public String currency = "";

        public int amount = 0;

        public String message = "";
    }
}
