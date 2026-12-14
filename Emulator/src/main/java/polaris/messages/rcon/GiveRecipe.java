package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.crafting.CraftingManager;
import polaris.hotel.crafting.CraftingRecipe;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;
import polaris.hotel.users.UserStats;

/**
 * Unlocks a secret crafting recipe for a user, online or offline (a CMS game reward), as crafting it the first time
 * on an altar does: the recipe is saved in {@code users_recipes} and the altar lists it from then on. Only enabled
 * secret recipes can be given; a recipe the user already has is refused. The client is not sent anything: the hotel
 * has no "recipe discovered" packet apart from the craft result, and the altar asks for its recipes when opened.
 */
public class GiveRecipe extends RCONMessage<GiveRecipe.GiveRecipeJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveRecipe.class);

    /** A unique key on (user_id, recipe) makes a second unlock write nothing. */
    private static final String INSERT_RECIPE = "INSERT IGNORE INTO users_recipes (user_id, recipe) VALUES (?, ?)";

    public GiveRecipe() {
        super(GiveRecipeJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveRecipeJSON json) {
        String validationError = check(json);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        CraftingManager crafting = environment.getCraftingManager();
        CraftingRecipe recipe = json.recipe_id > 0
                ? crafting.getRecipeById(json.recipe_id)
                : crafting.getRecipe(json.recipe_name.strip());
        if (recipe == null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "recipe not found";
            return;
        }

        if (!recipe.isSecret()) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "recipe is not secret";
            return;
        }

        UserManager users = environment.getUserManager();
        User user = users.getUser(json.user_id);
        UserInfo info = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id);
        if (info == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        if (user != null && user.getUserStats() != null && user.getUserStats().hasRecipe(recipe.getId())) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "recipe already unlocked";
            return;
        }

        boolean written;
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(INSERT_RECIPE)) {
            statement.setInt(1, info.getId());
            statement.setInt(2, recipe.getId());
            written = statement.executeUpdate() > 0;
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not give a crafting recipe over RCON", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give recipe";
            return;
        }

        // The user may have logged in while the row was written: their stats may have been read before it.
        User online = user != null ? user : users.getUser(info.getId());
        if (online != null) {
            remember(online.getUserStats(), recipe.getId());
        }

        if (!written) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "recipe already unlocked";
            return;
        }

        this.message = user != null ? "" : "offline";
    }

    /** Puts the recipe in the loaded stats, as {@link UserStats#addRecipe(int)} does after its insert. */
    static void remember(UserStats stats, int recipeId) {
        if (stats == null) {
            return;
        }
        synchronized (stats.secretRecipes) {
            if (!stats.hasRecipe(recipeId)) {
                stats.secretRecipes.add(recipeId);
            }
        }
    }

    /** Why the payload is refused, or null when it may be given (the recipe is looked up later). */
    static String check(GiveRecipeJSON json) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }

        boolean hasName = json.recipe_name != null && !json.recipe_name.isBlank();
        if (json.recipe_id <= 0 && !hasName) {
            return "invalid recipe";
        }

        return null;
    }

    static class GiveRecipeJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The recipe id (crafting_recipes.id); or leave it out and give recipe_name. */
        public int recipe_id = -1;

        /** The recipe's product name (crafting_recipes.product_name), when no recipe id is given. */
        @Size(max = 128, message = "invalid recipe")
        public String recipe_name = "";
    }
}
