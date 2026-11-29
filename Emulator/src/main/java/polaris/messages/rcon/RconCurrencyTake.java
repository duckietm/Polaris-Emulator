package polaris.messages.rcon;

import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.hotel.GameEnvironment;
import polaris.hotel.economy.EconomyInsufficientFundsException;
import polaris.hotel.economy.EconomyLedger;
import polaris.hotel.economy.EconomyMutationResult;
import polaris.hotel.economy.EconomyOperation;
import polaris.hotel.economy.EconomyOperationId;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.users.LedgerWalletMutation;
import polaris.hotel.users.User;
import polaris.messages.outgoing.users.UserCreditsComposer;
import polaris.messages.outgoing.users.UserPointsComposer;
import polaris.plugin.PluginManager;
import polaris.plugin.events.users.UserCreditsEvent;
import polaris.plugin.events.users.UserPointsEvent;

/**
 * The shared body of RCON {@code takecredits} and {@code takepoints}: removes an amount from a user's wallet, or
 * refuses and changes nothing.
 *
 * <p>Both paths go through the {@link EconomyLedger}, which locks the balance row ({@code SELECT ... FOR UPDATE}),
 * refuses a debit the balance does not cover and writes the {@code logs_economy} line in the same transaction, so a
 * take is atomic and never leaves a balance below zero. An online user is debited through
 * {@link LedgerWalletMutation} (under the wallet lock the hotel's own spending paths use), their in-memory wallet is
 * set to the committed balance and they are sent the same balance packets as after a purchase. An offline user is
 * debited in the database only.
 *
 * <p>Answers: {@code 0} taken ({@code ""} online, {@code "offline"} offline); {@code 5}
 * {@link RCONMessage#INSUFFICIENT_FUNDS} {@code "insufficient funds"} (nothing changed); {@code 2} {@code "user not
 * found"}; {@code 1} invalid payload or a plugin cancelled the take; {@code 4} the ledger failed (rolled back).
 */
final class RconCurrencyTake {
    static final String INSUFFICIENT_FUNDS = "insufficient funds";
    static final String USER_NOT_FOUND = "user not found";
    static final String CANCELLED = "cancelled by a plugin";
    static final String LEDGER_FAILED = "economy ledger failed";
    static final String OFFLINE = "offline";

    private static final Logger LOGGER = LoggerFactory.getLogger(RconCurrencyTake.class);

    /** What a take needs from the hotel; {@link Live} in production, an in-memory stand-in in tests. */
    interface Wallets {
        int maxAmount();

        User onlineUser(int userId);

        boolean userExists(int userId);

        /** Fires the plugin event of a debit; false when a plugin cancelled or changed it. */
        boolean pluginsAllowTake(User user, int currencyType, int amount);

        EconomyMutationResult takeOnline(User user, EconomyOperation operation) throws SQLException;

        EconomyMutationResult takeOffline(EconomyOperation operation) throws SQLException;

        /** Sends an online user their new balance. */
        void publish(User user, int currencyType, int delta);
    }

    /** What kind of take this is: its ledger operation, reason and operation-id namespace. */
    record Kind(String amountField, String operation, String reason, String operationNamespace) {}

    record Outcome(int status, String message) {}

    static final Kind CREDITS = new Kind("credits", "rcon_credit_take", "rcon.takecredits", "rcon:takecredits:");
    static final Kind POINTS = new Kind("points", "rcon_currency_take", "rcon.takepoints", "rcon:takepoints:");

    private RconCurrencyTake() {}

    static Outcome take(Wallets wallets, Kind kind, int userId, int currencyType, int amount) {
        String validationError = RconGrantGuard.validateUserId(userId);
        if (validationError == null && currencyType != EconomyLedger.CREDITS) {
            validationError = RconGrantGuard.validateCurrencyType(currencyType);
        }
        if (validationError == null) {
            validationError = RconGrantGuard.validatePositiveAmount(amount, wallets.maxAmount(), kind.amountField());
        }
        if (validationError != null) {
            return new Outcome(RCONMessage.STATUS_ERROR, validationError);
        }

        String namespace =
                kind.operationNamespace() + userId + (currencyType == EconomyLedger.CREDITS ? "" : ":" + currencyType);
        EconomyOperation operation = new EconomyOperation(
                EconomyOperationId.create(namespace),
                userId,
                null,
                kind.operation(),
                kind.reason(),
                currencyType,
                -amount,
                null,
                "");

        try {
            User user = wallets.onlineUser(userId);
            if (user != null) {
                if (!wallets.pluginsAllowTake(user, currencyType, amount)) {
                    return new Outcome(RCONMessage.STATUS_ERROR, CANCELLED);
                }
                wallets.takeOnline(user, operation);
                publishQuietly(wallets, user, currencyType, -amount);
                return new Outcome(RCONMessage.STATUS_OK, "");
            }

            if (!wallets.userExists(userId)) {
                return new Outcome(RCONMessage.USER_NOT_FOUND, USER_NOT_FOUND);
            }
            wallets.takeOffline(operation);
            return new Outcome(RCONMessage.STATUS_OK, OFFLINE);
        } catch (EconomyInsufficientFundsException notEnough) {
            return new Outcome(RCONMessage.INSUFFICIENT_FUNDS, INSUFFICIENT_FUNDS);
        } catch (SQLException | RuntimeException exception) {
            LOGGER.error("RCON {} for user {} failed and was rolled back", kind.reason(), userId, exception);
            return new Outcome(RCONMessage.SYSTEM_ERROR, LEDGER_FAILED);
        }
    }

    /** The take has committed: a failed packet must not turn it into an error answer. */
    private static void publishQuietly(Wallets wallets, User user, int currencyType, int delta) {
        try {
            wallets.publish(user, currencyType, delta);
        } catch (RuntimeException exception) {
            LOGGER.warn(
                    "Could not send the new balance to user {}",
                    user.getUserInfo().getId(),
                    exception);
        }
    }

    /** The running hotel. */
    static final class Live implements Wallets {
        @Override
        public int maxAmount() {
            ConfigurationManager config = WiredPlatform.configuration();
            return RconGrantGuard.parseMaxAmount(
                    config == null
                            ? null
                            : config.getValue(
                                    "rcon.grant.max_amount", String.valueOf(RconGrantGuard.DEFAULT_MAX_AMOUNT)));
        }

        @Override
        public User onlineUser(int userId) {
            GameEnvironment environment = WiredPlatform.gameEnvironment();
            return environment == null ? null : environment.getUserManager().getUser(userId);
        }

        @Override
        public boolean userExists(int userId) {
            return RconUserLookup.userExists(userId);
        }

        @Override
        public boolean pluginsAllowTake(User user, int currencyType, int amount) {
            PluginManager plugins = WiredPlatform.pluginManager();
            if (plugins == null) return true;

            if (currencyType == EconomyLedger.CREDITS) {
                UserCreditsEvent event = new UserCreditsEvent(user, -amount);
                return !plugins.fireEvent(event).isCancelled() && event.credits == -amount;
            }
            UserPointsEvent event = new UserPointsEvent(user, -amount, currencyType);
            return !plugins.fireEvent(event).isCancelled() && event.points == -amount && event.type == currencyType;
        }

        @Override
        public EconomyMutationResult takeOnline(User user, EconomyOperation operation) throws SQLException {
            return LedgerWalletMutation.execute(user, operation);
        }

        @Override
        public EconomyMutationResult takeOffline(EconomyOperation operation) throws SQLException {
            return EconomyLedger.execute(operation);
        }

        @Override
        public void publish(User user, int currencyType, int delta) {
            GameClient client = user.getClient();
            if (client == null) return;

            if (currencyType == EconomyLedger.CREDITS) {
                client.sendResponse(new UserCreditsComposer(user));
            } else {
                client.sendResponse(new UserPointsComposer(
                        user.getUserInfo().getCurrencyAmount(currencyType), delta, currencyType));
            }
        }
    }
}
