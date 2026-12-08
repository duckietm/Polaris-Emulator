package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import java.util.Map;
import polaris.Emulator;
import polaris.hotel.items.GiftCurrency;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionGift;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserItem;
import polaris.hotel.users.UserManager;
import polaris.messages.outgoing.inventory.InventoryRefreshComposer;

public class SendGift extends RCONMessage<SendGift.SendGiftJSON> {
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

        Item baseItem = null;
        if (currency == null) {
            if (json.itemid <= 0) {
                this.status = RCONMessage.STATUS_ERROR;
                this.message = Emulator.getTexts().getValue("commands.error.cmd_gift.not_a_number");
                return;
            }

            baseItem = Emulator.getGameEnvironment().getItemManager().getItem(json.itemid);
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

        User user = Emulator.getGameEnvironment().getUserManager().getUser(json.user_id);
        UserInfo userInfo = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id);
        if (userInfo == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = Emulator.getTexts()
                    .getValue("commands.error.cmd_gift.user_not_found")
                    .replace("%username%", json.user_id + "");
            return;
        }

        Item giftItem = this.randomGiftItem();
        UserItem item = currency != null || giftItem == null
                ? null
                : Emulator.getGameEnvironment()
                        .getItemManager()
                        .createGiftContent(userInfo.getId(), baseItem, 0, 0, "");
        if (giftItem == null || (currency == null && item == null)) {
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "gift configuration unavailable";
            return;
        }

        // A gift sent over RCON is from the hotel: trusted.
        String extraData = currency != null
                ? currency.giftData(sanitizeGiftMessage(json.message))
                : "1\t" + item.getId() + "\t0\t0\t0\t" + sanitizeGiftMessage(json.message) + "\t0\t0"
                        + InteractionGift.trustedSenderField(true);

        if (Emulator.getGameEnvironment().getItemManager().createGift(userInfo.getUsername(), giftItem, extraData, 0, 0)
                == null) {
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to create gift";
            return;
        }

        this.message = Emulator.getTexts()
                .getValue("commands.succes.cmd_gift")
                .replace("%username%", userInfo.getUsername())
                .replace(
                        "%itemname%",
                        currency != null
                                ? currency.describe()
                                : item.getBaseItem().getName());

        if (user != null) {
            user.getClient().sendResponse(new InventoryRefreshComposer());
        }
    }

    private Item randomGiftItem() {
        Map<Integer, Integer> giftFurnis = Emulator.getGameEnvironment()
                .getCatalogManager()
                .getGiftWrappingSnapshot()
                .furniture();
        int size = giftFurnis.size();
        if (size == 0) {
            return null;
        }

        Object[] giftIds = giftFurnis.values().toArray();
        return Emulator.getGameEnvironment().getItemManager().getItem((Integer)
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
