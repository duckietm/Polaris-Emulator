package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.core.TextsManager;
import polaris.hotel.GameEnvironment;
import polaris.hotel.users.User;
import polaris.hotel.users.UserBadge;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;
import polaris.hotel.users.inventory.BadgesComponent;
import polaris.messages.outgoing.users.AddUserBadgeComposer;

/**
 * Gives one or more badges ({@code badge} is a code, or codes separated by {@code ;}), online or offline. A badge the
 * user already owns is skipped with status 1 and an "already owns" line; every other one is given. An offline grant
 * is written all or none. The answer lines are joined with {@code \r}.
 */
public class GiveBadge extends RCONMessage<GiveBadge.GiveBadgeJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveBadge.class);

    /** users_badges.badge_code is a varchar(32). */
    static final int MAX_CODE_LENGTH = 32;

    private static final java.util.regex.Pattern CODE = java.util.regex.Pattern.compile("[A-Za-z0-9_\\-]+");

    public GiveBadge() {
        super(GiveBadgeJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveBadgeJSON json) {
        if (json.user_id <= 0) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "invalid user";
            return;
        }

        List<String> codes = codes(json.badge);
        if (codes == null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "invalid badge";
            return;
        }

        TextsManager texts = Emulator.getTexts();
        GameEnvironment environment = Emulator.getGameEnvironment();
        User user = environment.getUserManager().getUser(json.user_id);
        List<String> lines = new ArrayList<>();

        if (user != null) {
            String username = user.getUserInfo().getUsername();
            for (String code : codes) {
                if (user.getInventory().getBadgesComponent().hasBadge(code)) {
                    this.status = worse(this.status, RCONMessage.STATUS_ERROR);
                    lines.add(text(texts, "commands.error.cmd_badge.already_owned", username, code));
                    continue;
                }

                UserBadge badge = BadgesComponent.createBadge(code, user);
                if (badge == null) {
                    this.status = worse(this.status, RCONMessage.SYSTEM_ERROR);
                    lines.add("failed to give badge " + code);
                    continue;
                }

                if (user.getClient() != null) {
                    user.getClient().sendResponse(new AddUserBadgeComposer(badge));
                }
                lines.add(text(texts, "commands.succes.cmd_badge.given", username, code));
            }
            this.message = String.join("\r", lines);
            return;
        }

        UserInfo userInfo = UserManager.getOfflineUserInfo(json.user_id);
        if (userInfo == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        String username = userInfo.getUsername();
        Map<String, Integer> given = new LinkedHashMap<>();
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            boolean autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                for (String code : codes) {
                    if (owns(connection, userInfo.getId(), code)) {
                        this.status = worse(this.status, RCONMessage.STATUS_ERROR);
                        lines.add(text(texts, "commands.error.cmd_badge.already_owns", username, code));
                        continue;
                    }

                    given.put(code, insert(connection, userInfo.getId(), code));
                    lines.add(text(texts, "commands.succes.cmd_badge.given", username, code));
                }
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(autoCommit);
            }
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not give a badge over RCON", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give badge";
            return;
        }

        // A user who logged in while the rows were written gets them now instead of at the next login.
        User online = environment.getUserManager().getUser(userInfo.getId());
        if (online != null) {
            for (Map.Entry<String, Integer> entry : given.entrySet()) {
                BadgesComponent badges = online.getInventory().getBadgesComponent();
                if (badges.hasBadge(entry.getKey())) {
                    continue;
                }
                UserBadge badge = new UserBadge(entry.getValue(), entry.getKey(), 0, online);
                badge.needsInsert(false);
                badges.addBadge(badge);
                if (online.getClient() != null) {
                    online.getClient().sendResponse(new AddUserBadgeComposer(badge));
                }
            }
        }

        this.message = String.join("\r", lines);
    }

    /**
     * The codes to give, each once (the column compares them case-insensitively), or null when one is empty, too long
     * for users_badges or holds anything but letters, digits, {@code _} and {@code -}: then nothing is given.
     */
    static List<String> codes(String badge) {
        if (badge == null || badge.isBlank()) {
            return null;
        }

        Map<String, String> codes = new LinkedHashMap<>();
        for (String part : badge.split(";", -1)) {
            String code = part.strip();
            if (code.isEmpty()
                    || code.length() > MAX_CODE_LENGTH
                    || !CODE.matcher(code).matches()) {
                return null;
            }
            codes.putIfAbsent(code.toLowerCase(Locale.ROOT), code);
        }
        return new ArrayList<>(codes.values());
    }

    /** The status that wins when one answer has several outcomes: a system error over a refusal over success. */
    static int worse(int current, int next) {
        if (current == RCONMessage.SYSTEM_ERROR || next == RCONMessage.SYSTEM_ERROR) {
            return RCONMessage.SYSTEM_ERROR;
        }
        return Math.max(current, next);
    }

    private static String text(TextsManager texts, String key, String username, String code) {
        return texts.getValue(key).replace("%user%", username).replace("%badge%", code);
    }

    private static boolean owns(Connection connection, int userId, String code) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(slot_id) FROM users_badges WHERE user_id = ? AND badge_code = ? LIMIT 1")) {
            statement.setInt(1, userId);
            statement.setString(2, code);
            try (ResultSet set = statement.executeQuery()) {
                return set.next() && set.getInt(1) != 0;
            }
        }
    }

    private static int insert(Connection connection, int userId, String code) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO users_badges (`id`, `user_id`, `slot_id`, `badge_code`) VALUES (null, ?, 0, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, userId);
            statement.setString(2, code);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Unable to create user badge");
                }
                return keys.getInt(1);
            }
        }
    }

    static class GiveBadgeJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        @NotBlank(message = "invalid badge")
        @Size(max = 512, message = "invalid badge")
        @Pattern(regexp = "[A-Za-z0-9_\\-;]+", message = "invalid badge")
        public String badge;
    }
}
