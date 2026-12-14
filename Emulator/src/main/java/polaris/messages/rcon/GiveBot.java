package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.bots.Bot;
import polaris.hotel.bots.BotManager;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;
import polaris.messages.incoming.rooms.items.RoomItemInputGuard;
import polaris.messages.outgoing.inventory.AddBotComposer;
import polaris.messages.outgoing.inventory.AddUserItemComposer;

/**
 * Puts a bot straight into a user's bot inventory, online or offline (a CMS game reward). An online user sees it at
 * once; an offline user finds it at the next login. The bot inventory limit holds as for a bot bought in the shop.
 * Frank is not given here: placing him needs a permission the shop checks.
 */
public class GiveBot extends RCONMessage<GiveBot.GiveBotJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveBot.class);

    static final String DEFAULT_TYPE = "generic";
    static final String DEFAULT_NAME = "Bot";
    static final String DEFAULT_GENDER = "M";
    static final int MAXIMUM_MOTTO_LENGTH = 100;

    /** The bots.name column holds 25 characters, whatever hotel.bot.max.namelength says. */
    static final int NAME_COLUMN_LENGTH = 25;

    /** The bot types the shop sells to everyone. */
    static final Set<String> TYPES = Set.of("generic", "bartender", "visitor_log");

    public GiveBot() {
        super(GiveBotJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveBotJSON json) {
        String validationError = check(json);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        User user = environment.getUserManager().getUser(json.user_id);
        UserInfo userInfo = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id);
        if (userInfo == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        Map<String, String> data = new HashMap<>();
        data.put("name", orDefault(json.name, DEFAULT_NAME));
        data.put("motto", json.motto == null ? "" : json.motto.strip());
        data.put("figure", json.figure.strip());
        data.put("gender", orDefault(json.gender, DEFAULT_GENDER).toUpperCase(Locale.ROOT));
        String type = typeOrDefault(json.type);

        Bot bot;
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            int owned = user != null
                    ? user.getInventory().getBotsComponent().getBots().size()
                    : countInventoryBots(connection, userInfo.getId());
            if (owned >= BotManager.MAXIMUM_BOT_INVENTORY_SIZE) {
                this.status = RCONMessage.STATUS_ERROR;
                this.message = "bot inventory full";
                return;
            }

            bot = environment.getBotManager().createBot(connection, data, type, userInfo.getId());
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not give a bot over RCON", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give bot";
            return;
        }

        if (bot == null) {
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give bot";
            return;
        }

        // Looked up again: a user who logged in while the row was written gets the bot now. The bot inventory is
        // keyed by bot id, so one that already loaded it from the database is not doubled.
        User online = environment.getUserManager().getUser(userInfo.getId());
        if (online != null) {
            online.getInventory().getBotsComponent().addBot(bot);
            if (online.getClient() != null) {
                online.getClient().sendResponse(new AddBotComposer(bot));
                online.getClient()
                        .sendResponse(
                                new AddUserItemComposer(bot.getId(), AddUserItemComposer.AddUserItemCategory.BOT));
            }
        }

        this.message = online != null ? "" : "offline";
    }

    /** Why the payload is refused, or null when the bot may be given. */
    static String check(GiveBotJSON json) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }

        if (!TYPES.contains(typeOrDefault(json.type))) {
            return "invalid type";
        }

        if (json.figure == null || !RoomItemInputGuard.isValidFigure(json.figure.strip())) {
            return "invalid figure";
        }

        String name = orDefault(json.name, DEFAULT_NAME);
        if (name.length() > Math.min(BotManager.MAXIMUM_NAME_LENGTH, NAME_COLUMN_LENGTH)
                || name.chars().anyMatch(Character::isISOControl)) {
            return "invalid name";
        }

        if (json.motto != null
                && (json.motto.strip().length() > MAXIMUM_MOTTO_LENGTH
                        || json.motto.chars().anyMatch(Character::isISOControl))) {
            return "invalid motto";
        }

        String gender = orDefault(json.gender, DEFAULT_GENDER).toUpperCase(Locale.ROOT);
        if (!gender.equals("M") && !gender.equals("F")) {
            return "invalid gender";
        }

        return null;
    }

    static String typeOrDefault(String type) {
        return orDefault(type, DEFAULT_TYPE).toLowerCase(Locale.ROOT);
    }

    private static String orDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.strip();
    }

    static int countInventoryBots(Connection connection, int userId) throws SQLException {
        try (PreparedStatement statement =
                connection.prepareStatement("SELECT COUNT(*) FROM bots WHERE user_id = ? AND room_id = 0")) {
            statement.setInt(1, userId);
            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? set.getInt(1) : 0;
            }
        }
    }

    static class GiveBotJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** generic (default), bartender or visitor_log. */
        @Size(max = 32, message = "invalid type")
        public String type = DEFAULT_TYPE;

        /** The bot's look, e.g. "hr-100.hd-180-1.ch-210-66.lg-270-82.sh-290-80". */
        @Size(max = RoomItemInputGuard.MAX_LOOK_LENGTH, message = "invalid figure")
        public String figure;

        /** Up to 15 characters; default "Bot". */
        @Size(max = 64, message = "invalid name")
        public String name = DEFAULT_NAME;

        @Size(max = 256, message = "invalid motto")
        public String motto = "";

        /** M (default) or F. */
        @Size(max = 1, message = "invalid gender")
        public String gender = DEFAULT_GENDER;
    }
}
