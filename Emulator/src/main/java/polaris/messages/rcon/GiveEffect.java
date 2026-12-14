package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import java.sql.Connection;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;
import polaris.hotel.users.inventory.EffectsComponent;

/**
 * Gives an avatar effect, online or offline (a CMS game reward). {@code duration} is the seconds one copy lasts once
 * the player switches it on (default one day); 0 makes it permanent. {@code amount} copies are stacked, as buying
 * the effect that many times in the shop would (at most 100 per effect). An online user gets it in the effects list
 * at once; an offline user finds it at the next login.
 */
public class GiveEffect extends RCONMessage<GiveEffect.GiveEffectJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveEffect.class);

    static final int DEFAULT_DURATION = 86400;

    /** The stack an effect can hold (users_effects.total is capped at 100). */
    static final int MAX_AMOUNT = 100;

    public GiveEffect() {
        super(GiveEffectJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveEffectJSON json) {
        String validationError = check(json);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        User user = environment.getUserManager().getUser(json.user_id);
        if (user != null) {
            // The open inventory owns the row while the user is online (it writes it back at logout): add it there.
            EffectsComponent effects = user.getInventory().getEffectsComponent();
            for (int i = 0; i < json.amount; i++) {
                effects.createEffect(json.effect_id, json.duration);
            }
            this.message = "";
            return;
        }

        UserInfo userInfo = UserManager.getOfflineUserInfo(json.user_id);
        if (userInfo == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        EffectsComponent.UserEffect effect = null;
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            // All copies or none: a failed grant the CMS retries must not give some copies twice.
            boolean autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                for (int i = 0; i < json.amount; i++) {
                    effect =
                            EffectsComponent.persistEffect(connection, userInfo.getId(), json.effect_id, json.duration);
                }
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(autoCommit);
            }
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not give an effect over RCON", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give effect";
            return;
        }

        // A user who logged in while the row was written gets it now instead of at the next login; one who had
        // already loaded the effect takes the new stack, or logging out would write the old one back.
        User online = environment.getUserManager().getUser(userInfo.getId());
        if (online != null && effect != null) {
            online.getInventory().getEffectsComponent().publishPersistedEffect(effect);
        }

        this.message = online != null ? "" : "offline";
    }

    /** Why the payload is refused, or null when the effect may be given. */
    static String check(GiveEffectJSON json) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }

        if (json.effect_id <= 0) {
            return "invalid effect";
        }

        if (json.duration < 0) {
            return "invalid duration";
        }

        if (json.amount <= 0) {
            return "invalid amount";
        }

        return json.amount > MAX_AMOUNT ? "amount exceeds rcon grant ceiling" : null;
    }

    static class GiveEffectJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The avatar effect id, as the client numbers its effects. */
        public int effect_id = -1;

        /** Seconds one copy lasts once switched on; 0 = permanent. */
        public int duration = DEFAULT_DURATION;

        public int amount = 1;
    }
}
