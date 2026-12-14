package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.catalog.ClothItem;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.users.User;
import polaris.hotel.users.inventory.WardrobeComponent;
import polaris.messages.outgoing.generic.alerts.BubbleAlertComposer;
import polaris.messages.outgoing.generic.alerts.BubbleAlertKeys;
import polaris.messages.outgoing.users.UserClothesComposer;

/**
 * Unlocks a clothing item (a {@code catalog_clothing} row) for a user, online or offline (a CMS game reward). An
 * online user gets its figure sets at once, so a look with them can be saved without logging in again.
 */
public class GiveUserClothing extends RCONMessage<GiveUserClothing.JSONGiveUserClothing> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveUserClothing.class);

    public GiveUserClothing() {
        super(GiveUserClothing.JSONGiveUserClothing.class);
    }

    @Override
    public void handle(Gson gson, GiveUserClothing.JSONGiveUserClothing object) {
        if (object.user_id <= 0 || object.clothing_id <= 0) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "invalid user or clothing";
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        DataSource dataSource = Emulator.getDatabase().getDataSource();

        try {
            if (environment.getUserManager().getUser(object.user_id) == null
                    && !userExists(dataSource, object.user_id)) {
                this.status = RCONMessage.USER_NOT_FOUND;
                this.message = "user not found";
                return;
            }

            if (!clothingExists(dataSource, object.clothing_id)) {
                this.status = RCONMessage.STATUS_ERROR;
                this.message = "clothing not found";
                return;
            }

            try (Connection connection = dataSource.getConnection();
                    PreparedStatement statement = connection.prepareStatement(
                            "INSERT IGNORE INTO users_clothing (user_id, clothing_id) VALUES (?, ?)")) {
                statement.setInt(1, object.user_id);
                statement.setInt(2, object.clothing_id);
                statement.executeUpdate();
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to grant clothing";
            return;
        }

        // Looked up after the write: a user who logged in meanwhile may have loaded the row already (the sets are
        // sets, so adding it again changes nothing).
        User user = environment.getUserManager().getUser(object.user_id);
        if (user != null) {
            addToWardrobe(
                    user.getInventory().getWardrobeComponent(),
                    object.clothing_id,
                    environment.getCatalogManager().getClothingSnapshot().get(object.clothing_id));

            GameClient client = user.getClient();
            if (client != null) {
                client.sendResponse(new UserClothesComposer(user));
                client.sendResponse(new BubbleAlertComposer(BubbleAlertKeys.FIGURESET_REDEEMED.key));
            }
        }

        this.message = "granted clothing";
    }

    /**
     * Adds the clothing and its figure sets to a loaded wardrobe, as a redeemed clothing furni does. The sets are what
     * saving a look is checked against. Clothing the hotel has not loaded yet only adds its id; its sets come with
     * the next login.
     */
    static void addToWardrobe(WardrobeComponent wardrobe, int clothingId, ClothItem clothing) {
        wardrobe.getClothing().add(clothingId);
        if (clothing == null || clothing.setId == null) {
            return;
        }
        for (int setId : clothing.setId) {
            wardrobe.getClothingSets().add(setId);
        }
    }

    private static boolean userExists(DataSource dataSource, int userId) throws SQLException {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement =
                        connection.prepareStatement("SELECT id FROM users WHERE id = ? LIMIT 1")) {
            statement.setInt(1, userId);
            try (ResultSet set = statement.executeQuery()) {
                return set.next();
            }
        }
    }

    private static boolean clothingExists(DataSource dataSource, int clothingId) throws SQLException {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement =
                        connection.prepareStatement("SELECT id FROM catalog_clothing WHERE id = ? LIMIT 1")) {
            statement.setInt(1, clothingId);
            try (ResultSet set = statement.executeQuery()) {
                return set.next();
            }
        }
    }

    static class JSONGiveUserClothing {
        @Positive(message = "invalid user")
        public int user_id;

        @Positive(message = "invalid clothing")
        public int clothing_id;
    }
}
