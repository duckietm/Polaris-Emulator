package polaris.hotel.items.interactions.wired.effects;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import polaris.Emulator;
import polaris.hotel.bots.Bot;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredEffect;
import polaris.hotel.items.interactions.wired.WiredInputGuard;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomChatMessage;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.wired.WiredEffectType;
import polaris.hotel.wired.core.WiredBotSourceUtil;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wired.core.WiredTextPlaceholderUtil;
import polaris.hotel.wired.protocol.WiredOfficialSources;
import polaris.messages.ServerMessage;
import polaris.messages.incoming.wired.WiredSaveException;

public class WiredEffectBotTalk extends InteractionWiredEffect implements WiredOfficialSources {
    public static final WiredEffectType type = WiredEffectType.BOT_TALK;

    private int mode;
    private String botName = "";
    private String message = "";
    private int botSource = WiredBotSourceUtil.SOURCE_BOT_NAME;
    private int bubbleWidthOverride = RoomChatMessage.NO_BUBBLE_WIDTH_OVERRIDE;
    /** Official "hide the bot name": the bubble shows the message without the bot's name. */
    private boolean hideBotName = false;

    public WiredEffectBotTalk(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectBotTalk(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    public void serializeWiredData(ServerMessage message, Room room) {
        message.appendBoolean(false);
        message.appendInt(5);
        message.appendInt(0);
        message.appendInt(this.getBaseItem().getSpriteId());
        message.appendInt(this.getId());
        message.appendString(this.botName + "" + ((char) 9) + "" + this.message);
        message.appendInt(3);
        message.appendInt(this.mode);
        message.appendInt(this.bubbleWidthOverride);
        message.appendInt(this.hideBotName ? 1 : 0);
        message.appendInt(0);
        message.appendInt(this.getType().code);
        message.appendInt(this.getDelay());
        message.appendInt(0);
    }

    @Override
    public int[] officialFurniSources() {
        return new int[] {};
    }

    @Override
    public int[] officialUserSources() {
        return new int[] {this.botSource};
    }

    @Override
    public boolean saveData(WiredSettings settings, GameClient gameClient) throws WiredSaveException {
        if (settings.getIntParams().length < 1) throw new WiredSaveException("Mode is invalid");
        // Official layout: [talk / shout, bubble width, hide the bot name]; the bots are user slot 0.
        int mode = settings.getIntParams()[0];
        this.botSource =
                WiredBotSourceUtil.normalizeBotSource(settings.userSource(0, WiredBotSourceUtil.SOURCE_BOT_NAME));
        this.bubbleWidthOverride = RoomChatMessage.normalizeBubbleWidthOverride(
                (settings.getIntParams().length > 1)
                        ? settings.getIntParams()[1]
                        : RoomChatMessage.NO_BUBBLE_WIDTH_OVERRIDE);
        this.hideBotName = settings.getIntParams().length > 2 && settings.getIntParams()[2] == 1;

        if (mode != 0 && mode != 1) throw new WiredSaveException("Mode is invalid");

        String[] data = splitTalkText(settings.getStringParam());

        int delay = settings.getDelay();

        if (delay > Emulator.getConfig().getInt("hotel.wired.max_delay", WiredInputGuard.DEFAULT_MAX_DELAY))
            throw new WiredSaveException("Delay too long");

        this.setDelay(delay);
        this.botName = data[0].substring(
                0, Math.min(data[0].length(), Emulator.getConfig().getInt("hotel.wired.message.max_length", 100)));
        // Bot chat lines saved in the bot's own settings go through the word filter; a box made the bot say
        // anything to the whole room.
        this.message = WiredEffectUserMessage.filter(
                data[1].substring(
                        0,
                        Math.min(
                                data[1].length(),
                                Emulator.getConfig().getInt("hotel.wired.bot.message.max_length", 400))),
                gameClient);
        this.mode = mode;

        return true;
    }

    @Override
    public WiredEffectType getType() {
        return type;
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();
        RoomUnit roomUnit = ctx.actor().orElse(null);
        String message = this.message;

        User user = roomUnit != null ? room.getUser(roomUnit) : null;

        if (user != null) {
            message = message.replace(
                            Emulator.getTexts().getValue("wired.variable.username", "%username%"),
                            user.getUserInfo().getUsername())
                    .replace(
                            Emulator.getTexts().getValue("wired.variable.credits", "%credits%"),
                            user.getUserInfo().getCredits() + "")
                    .replace(
                            Emulator.getTexts().getValue("wired.variable.pixels", "%pixels%"),
                            user.getUserInfo().getPixels() + "")
                    .replace(
                            Emulator.getTexts().getValue("wired.variable.points", "%points%"),
                            user.getUserInfo()
                                            .getCurrencyAmount(
                                                    Emulator.getConfig().getInt("seasonal.primary.type")) + "")
                    .replace(Emulator.getTexts().getValue("wired.variable.owner", "%owner%"), room.getOwnerName())
                    .replace(
                            Emulator.getTexts().getValue("wired.variable.item_count", "%item_count%"),
                            room.itemCount() + "")
                    .replace(Emulator.getTexts().getValue("wired.variable.roomname", "%roomname%"), room.getName())
                    .replace(
                            Emulator.getTexts().getValue("wired.variable.user_count", "%user_count%"),
                            room.getUserCount() + "");
        }

        message = WiredTextPlaceholderUtil.applyUsernamePlaceholders(ctx, message);

        List<Bot> bots = WiredBotSourceUtil.resolveBots(ctx, room, this.botSource, this.botName);

        for (Bot bot : bots) {
            String botMessage =
                    message.replace(Emulator.getTexts().getValue("wired.variable.name", "%name%"), bot.getName());

            if (!WiredManager.triggerUserSays(room, bot.getRoomUnit(), botMessage)) {
                if (this.mode == 1) {
                    bot.shout(
                            botMessage,
                            this.bubbleWidthOverride,
                            this.hideBotName,
                            WiredEffectWhisper.withinChatLimits(room));
                } else {
                    bot.talk(
                            botMessage,
                            this.bubbleWidthOverride,
                            this.hideBotName,
                            WiredEffectWhisper.withinChatLimits(room));
                }
            }
        }
    }

    @Deprecated
    @Override
    public boolean execute(RoomUnit roomUnit, Room room, Object[] stuff) {
        return false;
    }

    public int getBubbleWidthOverride() {
        return this.bubbleWidthOverride;
    }

    boolean isHideBotName() {
        return this.hideBotName;
    }

    @Override
    public String getWiredData() {
        JsonData data = new JsonData(
                this.botName, this.mode, this.message, this.getDelay(), this.botSource, this.bubbleWidthOverride);
        data.hideBotName = this.hideBotName;
        return WiredManager.getGson().toJson(data);
    }

    @Override
    public void loadWiredData(ResultSet set, Room room) throws SQLException {
        String wiredData = set.getString("wired_data");

        JsonData jsonData = WiredEffectPayloadGuard.fromJson(wiredData, JsonData.class);
        if (jsonData != null) {
            this.setDelay(WiredEffectPayloadGuard.delay(jsonData.delay));
            this.mode = WiredEffectPayloadGuard.mode(jsonData.mode);
            this.botName = WiredEffectPayloadGuard.text(jsonData.bot_name);
            this.message = jsonData.message != null ? jsonData.message : "";
            this.botSource = (jsonData.botSource != null)
                    ? WiredBotSourceUtil.normalizeBotSource(jsonData.botSource)
                    : WiredBotSourceUtil.SOURCE_BOT_NAME;
            this.bubbleWidthOverride = RoomChatMessage.normalizeBubbleWidthOverride(
                    (jsonData.bubbleWidthOverride != null)
                            ? jsonData.bubbleWidthOverride
                            : RoomChatMessage.NO_BUBBLE_WIDTH_OVERRIDE);
            this.hideBotName = jsonData.hideBotName;
        } else {
            String[] data = wiredData != null ? wiredData.split(((char) 9) + "") : new String[0];

            if (data.length == 4) {
                this.setDelay(WiredEffectPayloadGuard.parseDelay(data[0]));
                this.mode = WiredEffectPayloadGuard.mode(WiredEffectPayloadGuard.parseInt(data[1], 0));
                this.botName = WiredEffectPayloadGuard.text(data[2]);
                this.message = data[3];
            }

            this.needsUpdate(true);
            this.botSource = WiredBotSourceUtil.SOURCE_BOT_NAME;
        }
    }

    @Override
    public void onPickUp() {
        this.mode = 0;
        this.botName = "";
        this.message = "";
        this.botSource = WiredBotSourceUtil.SOURCE_BOT_NAME;
        this.bubbleWidthOverride = RoomChatMessage.NO_BUBBLE_WIDTH_OVERRIDE;
        this.hideBotName = false;
        this.setDelay(0);
    }

    @Override
    public boolean requiresTriggeringUser() {
        return WiredBotSourceUtil.requiresTriggeringUser(this.botSource)
                || WiredTextPlaceholderUtil.requiresActor(this.getRoom(), this);
    }

    public int getMode() {
        return this.mode;
    }

    public void setMode(int mode) {
        this.mode = mode;
    }

    public String getBotName() {
        return this.botName;
    }

    public void setBotName(String botName) {
        this.botName = botName;
    }

    public String getMessage() {
        return this.message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    @Override
    protected long requiredCooldown() {
        return 500;
    }

    /**
     * The saved "bot TAB message" read as Habbo reads it: trailing empty fields are dropped, a lone
     * field is the message with no bot, and any further tab belongs to the message. So "Robbie\t"
     * is the message "Robbie" with no bot.
     *
     * @return the bot name and the message, never null
     */
    static String[] splitTalkText(String text) {
        String[] fields = (text == null) ? new String[0] : text.split("\t");

        if (fields.length == 0) {
            return new String[] {"", ""};
        }

        if (fields.length == 1) {
            return new String[] {"", fields[0]};
        }

        return new String[] {fields[0], String.join("\t", Arrays.copyOfRange(fields, 1, fields.length))};
    }

    static class JsonData {
        String bot_name;
        int mode;
        String message;
        int delay;
        Integer botSource;
        Integer bubbleWidthOverride;
        boolean hideBotName;

        public JsonData(String bot_name, int mode, String message, int delay, int botSource, int bubbleWidthOverride) {
            this.bot_name = bot_name;
            this.mode = mode;
            this.message = message;
            this.delay = delay;
            this.botSource = botSource;
            this.bubbleWidthOverride = bubbleWidthOverride;
        }
    }
}
