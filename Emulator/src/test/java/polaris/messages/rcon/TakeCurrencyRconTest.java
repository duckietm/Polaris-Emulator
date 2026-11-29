package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import polaris.hotel.economy.EconomyLedger;
import polaris.hotel.economy.EconomyMutationResult;
import polaris.hotel.economy.EconomyOperation;
import polaris.hotel.users.LedgerWalletMutation;
import polaris.hotel.users.OnlineWallets;
import polaris.hotel.users.User;

/** RCON {@code takecredits} / {@code takepoints}: take what the balance covers, refuse the rest, change nothing then. */
class TakeCurrencyRconTest {
    private static final Gson GSON = new Gson();
    private static final int USER = 7;

    /**
     * The hotel's wallets in memory, with the real ledger's balance rule ({@link EconomyLedger#checkedBalance}): a
     * mutation is applied and recorded only when the rule accepts it.
     */
    private static final class Wallets implements RconCurrencyTake.Wallets {
        final Map<String, Integer> balances = new HashMap<>();
        final Map<Integer, User> online = new HashMap<>();
        final Set<Integer> existing = new HashSet<>();
        final List<EconomyOperation> ledger = new ArrayList<>();
        final List<String> published = new ArrayList<>();
        final List<String> paths = new ArrayList<>();
        int maxAmount = RconGrantGuard.DEFAULT_MAX_AMOUNT;
        boolean pluginsAllow = true;
        SQLException failure;
        RuntimeException publishFailure;

        Wallets balance(int currencyType, int amount) {
            this.balances.put(key(USER, currencyType), amount);
            this.existing.add(USER);
            return this;
        }

        Wallets online() {
            this.online.put(USER, OnlineWallets.online(USER));
            return this;
        }

        int balanceOf(int currencyType) {
            return this.balances.getOrDefault(key(USER, currencyType), 0);
        }

        private static String key(int userId, int currencyType) {
            return userId + ":" + currencyType;
        }

        private synchronized EconomyMutationResult apply(EconomyOperation operation) throws SQLException {
            if (this.failure != null) throw this.failure;
            String key = key(operation.userId(), operation.currencyType());
            int before = this.balances.getOrDefault(key, 0);
            int after = EconomyLedger.checkedBalance(before, operation.delta());
            this.balances.put(key, after);
            this.ledger.add(operation);
            return new EconomyMutationResult(before, after, true);
        }

        @Override
        public int maxAmount() {
            return this.maxAmount;
        }

        @Override
        public User onlineUser(int userId) {
            return this.online.get(userId);
        }

        @Override
        public boolean userExists(int userId) {
            return this.existing.contains(userId);
        }

        @Override
        public boolean pluginsAllowTake(User user, int currencyType, int amount) {
            return this.pluginsAllow;
        }

        @Override
        public EconomyMutationResult takeOnline(User user, EconomyOperation operation) throws SQLException {
            this.paths.add("online");
            return LedgerWalletMutation.coordinated(user, () -> this.apply(operation));
        }

        @Override
        public EconomyMutationResult takeOffline(EconomyOperation operation) throws SQLException {
            this.paths.add("offline");
            return this.apply(operation);
        }

        @Override
        public void publish(User user, int currencyType, int delta) {
            if (this.publishFailure != null) throw this.publishFailure;
            this.published.add(currencyType + ":" + delta);
        }
    }

    private static TakeCredits takeCredits(Wallets wallets, String json) {
        TakeCredits command = new TakeCredits(wallets);
        TakeCredits.JSONTakeCredits payload = GSON.fromJson(json, TakeCredits.JSONTakeCredits.class);
        if (command.validate(payload)) command.handle(GSON, payload);
        return command;
    }

    private static TakePoints takePoints(Wallets wallets, String json) {
        TakePoints command = new TakePoints(wallets);
        TakePoints.JSONTakePoints payload = GSON.fromJson(json, TakePoints.JSONTakePoints.class);
        if (command.validate(payload)) command.handle(GSON, payload);
        return command;
    }

    private static String credits(int amount) {
        return "{\"user_id\":" + USER + ",\"credits\":" + amount + "}";
    }

    private static String points(int amount, int type) {
        return "{\"user_id\":" + USER + ",\"points\":" + amount + ",\"type\":" + type + "}";
    }

    @Test
    void anOnlineUserIsDebitedThroughTheirWalletAndSeesTheNewBalance() {
        Wallets wallets = new Wallets().balance(EconomyLedger.CREDITS, 100).online();

        TakeCredits command = takeCredits(wallets, credits(40));

        assertEquals(RCONMessage.STATUS_OK, command.status);
        assertEquals("", command.message);
        assertEquals(60, wallets.balanceOf(EconomyLedger.CREDITS));
        assertEquals(List.of("online"), wallets.paths);
        assertEquals(List.of(EconomyLedger.CREDITS + ":-40"), wallets.published);
    }

    @Test
    void theLedgerLineNamesTheRconTake() {
        Wallets wallets = new Wallets().balance(EconomyLedger.CREDITS, 100).online();

        takeCredits(wallets, credits(40));

        EconomyOperation entry = wallets.ledger.getFirst();
        assertEquals(USER, entry.userId());
        assertNull(entry.actorId());
        assertEquals(EconomyLedger.CREDITS, entry.currencyType());
        assertEquals(-40, entry.delta());
        assertEquals("rcon_credit_take", entry.operation());
        assertEquals("rcon.takecredits", entry.reason());
        assertTrue(entry.operationId().startsWith("rcon:takecredits:7:"), entry.operationId());
    }

    @Test
    void anOnlineUserWhoCannotCoverTheAmountIsRefusedAndKeepsEverything() {
        Wallets wallets = new Wallets().balance(EconomyLedger.CREDITS, 30).online();

        TakeCredits command = takeCredits(wallets, credits(31));

        assertEquals(RCONMessage.INSUFFICIENT_FUNDS, command.status);
        assertEquals("insufficient funds", command.message);
        assertEquals(30, wallets.balanceOf(EconomyLedger.CREDITS));
        assertEquals(List.of(), wallets.ledger);
        assertEquals(List.of(), wallets.published);
    }

    @Test
    void theWholeBalanceCanBeTakenButNeverMore() {
        Wallets wallets = new Wallets().balance(EconomyLedger.CREDITS, 50);

        assertEquals(RCONMessage.STATUS_OK, takeCredits(wallets, credits(50)).status);
        assertEquals(0, wallets.balanceOf(EconomyLedger.CREDITS));
        assertEquals(RCONMessage.INSUFFICIENT_FUNDS, takeCredits(wallets, credits(1)).status);
        assertEquals(0, wallets.balanceOf(EconomyLedger.CREDITS));
        assertEquals(1, wallets.ledger.size());
    }

    @Test
    void anOfflineUserIsDebitedInTheLedgerOnly() {
        Wallets wallets = new Wallets().balance(EconomyLedger.CREDITS, 100);

        TakeCredits command = takeCredits(wallets, credits(25));

        assertEquals(RCONMessage.STATUS_OK, command.status);
        assertEquals("offline", command.message);
        assertEquals(75, wallets.balanceOf(EconomyLedger.CREDITS));
        assertEquals(List.of("offline"), wallets.paths);
        assertEquals(List.of(), wallets.published);
        assertEquals("rcon.takecredits", wallets.ledger.getFirst().reason());
    }

    @Test
    void anOfflineUserWhoCannotCoverTheAmountIsRefusedAndKeepsEverything() {
        Wallets wallets = new Wallets().balance(EconomyLedger.CREDITS, 10);

        TakeCredits command = takeCredits(wallets, credits(11));

        assertEquals(RCONMessage.INSUFFICIENT_FUNDS, command.status);
        assertEquals("insufficient funds", command.message);
        assertEquals(10, wallets.balanceOf(EconomyLedger.CREDITS));
        assertEquals(List.of(), wallets.ledger);
    }

    @Test
    void anUnknownUserIsReportedAndNothingIsWritten() {
        Wallets wallets = new Wallets();

        TakeCredits command = takeCredits(wallets, credits(5));

        assertEquals(RCONMessage.USER_NOT_FOUND, command.status);
        assertEquals("user not found", command.message);
        assertEquals(List.of(), wallets.paths);
        assertEquals(List.of(), wallets.ledger);
    }

    @Test
    void zeroNegativeAndOversizedAmountsAndBadUsersAreRefusedBeforeTheLedger() {
        Wallets wallets =
                new Wallets().balance(EconomyLedger.CREDITS, 5_000_000).online();

        TakeCredits zero = takeCredits(wallets, credits(0));
        assertEquals(RCONMessage.STATUS_ERROR, zero.status);
        assertEquals("invalid credits", zero.message);

        TakeCredits negative = takeCredits(wallets, credits(-5));
        assertEquals(RCONMessage.STATUS_ERROR, negative.status);
        assertEquals("invalid credits", negative.message);

        TakeCredits tooLarge = takeCredits(wallets, credits(RconGrantGuard.DEFAULT_MAX_AMOUNT + 1));
        assertEquals(RCONMessage.STATUS_ERROR, tooLarge.status);
        assertEquals("credits exceeds rcon grant ceiling", tooLarge.message);

        TakeCredits noUser = takeCredits(wallets, "{\"user_id\":0,\"credits\":5}");
        assertEquals(RCONMessage.STATUS_ERROR, noUser.status);
        assertEquals("invalid user", noUser.message);

        assertEquals(List.of(), wallets.ledger);
        assertEquals(5_000_000, wallets.balanceOf(EconomyLedger.CREDITS));
    }

    @Test
    void theHandlerGuardsTheAmountEvenWithoutPayloadValidation() {
        Wallets wallets = new Wallets().balance(EconomyLedger.CREDITS, 100).online();
        wallets.maxAmount = 50;
        TakeCredits.JSONTakeCredits payload = new TakeCredits.JSONTakeCredits();
        payload.user_id = USER;

        payload.credits = -10;
        TakeCredits negative = new TakeCredits(wallets);
        negative.handle(GSON, payload);
        assertEquals(RCONMessage.STATUS_ERROR, negative.status);
        assertEquals("invalid credits", negative.message);

        payload.credits = 51;
        TakeCredits overCeiling = new TakeCredits(wallets);
        overCeiling.handle(GSON, payload);
        assertEquals(RCONMessage.STATUS_ERROR, overCeiling.status);
        assertEquals("credits exceeds rcon grant ceiling", overCeiling.message);

        assertEquals(100, wallets.balanceOf(EconomyLedger.CREDITS));
        assertEquals(List.of(), wallets.ledger);
    }

    @Test
    void pointsAreTakenPerCurrencyTypeOnlineAndOffline() {
        Wallets wallets = new Wallets().balance(5, 20).balance(0, 10).online();

        TakePoints diamonds = takePoints(wallets, points(15, 5));
        assertEquals(RCONMessage.STATUS_OK, diamonds.status);
        assertEquals(5, wallets.balanceOf(5));
        assertEquals(10, wallets.balanceOf(0), "another currency is untouched");
        assertEquals(List.of("5:-15"), wallets.published);

        EconomyOperation entry = wallets.ledger.getFirst();
        assertEquals(5, entry.currencyType());
        assertEquals(-15, entry.delta());
        assertEquals("rcon_currency_take", entry.operation());
        assertEquals("rcon.takepoints", entry.reason());
        assertTrue(entry.operationId().startsWith("rcon:takepoints:7:5:"), entry.operationId());

        wallets.online.clear();
        TakePoints duckets = takePoints(wallets, points(10, 0));
        assertEquals(RCONMessage.STATUS_OK, duckets.status);
        assertEquals("offline", duckets.message);
        assertEquals(0, wallets.balanceOf(0));
    }

    @Test
    void pointsTheUserDoesNotHaveAreRefused() {
        Wallets wallets = new Wallets().balance(5, 20).online();

        TakePoints online = takePoints(wallets, points(21, 5));
        assertEquals(RCONMessage.INSUFFICIENT_FUNDS, online.status);
        assertEquals("insufficient funds", online.message);

        TakePoints neverHeld = takePoints(wallets, points(1, 103));
        assertEquals(RCONMessage.INSUFFICIENT_FUNDS, neverHeld.status, "a currency without a row is a zero balance");

        wallets.online.clear();
        TakePoints offline = takePoints(wallets, points(21, 5));
        assertEquals(RCONMessage.INSUFFICIENT_FUNDS, offline.status);

        assertEquals(20, wallets.balanceOf(5));
        assertEquals(List.of(), wallets.ledger);
        assertEquals(List.of(), wallets.published);
    }

    @Test
    void invalidPointPayloadsAreRefused() {
        Wallets wallets = new Wallets().balance(5, 20);

        TakePoints badType = takePoints(wallets, points(5, -1));
        assertEquals(RCONMessage.STATUS_ERROR, badType.status);
        assertEquals("invalid currency type", badType.message);

        TakePoints zero = takePoints(wallets, points(0, 5));
        assertEquals("invalid points", zero.message);

        TakePoints tooLarge = takePoints(wallets, points(RconGrantGuard.DEFAULT_MAX_AMOUNT + 1, 5));
        assertEquals("points exceeds rcon grant ceiling", tooLarge.message);

        TakePoints unknown = takePoints(new Wallets(), points(5, 5));
        assertEquals(RCONMessage.USER_NOT_FOUND, unknown.status);

        assertEquals(List.of(), wallets.ledger);
    }

    @Test
    void aPluginThatCancelsTheTakeRefusesIt() {
        Wallets wallets = new Wallets().balance(EconomyLedger.CREDITS, 100).online();
        wallets.pluginsAllow = false;

        TakeCredits command = takeCredits(wallets, credits(10));

        assertEquals(RCONMessage.STATUS_ERROR, command.status);
        assertEquals("cancelled by a plugin", command.message);
        assertEquals(100, wallets.balanceOf(EconomyLedger.CREDITS));
        assertEquals(List.of(), wallets.ledger);
    }

    @Test
    void aLedgerFailureIsASystemErrorAndNotInsufficientFunds() {
        Wallets wallets = new Wallets().balance(EconomyLedger.CREDITS, 100);
        wallets.failure = new SQLException("connection lost");

        TakeCredits command = takeCredits(wallets, credits(10));

        assertEquals(RCONMessage.SYSTEM_ERROR, command.status);
        assertEquals("economy ledger failed", command.message);
        assertEquals(100, wallets.balanceOf(EconomyLedger.CREDITS));
    }

    @Test
    void aBalancePacketThatCannotBeSentDoesNotUndoTheAnswer() {
        Wallets wallets = new Wallets().balance(EconomyLedger.CREDITS, 100).online();
        wallets.publishFailure = new IllegalStateException("channel closed");

        TakeCredits command = takeCredits(wallets, credits(10));

        assertEquals(RCONMessage.STATUS_OK, command.status, "the take committed, so it must be reported as done");
        assertEquals(90, wallets.balanceOf(EconomyLedger.CREDITS));
    }

    @Test
    void theHotelWiringUsesTheAtomicLedgerPathsAndTheHotelsBalancePackets() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/RconCurrencyTake.java"));

        assertTrue(
                source.contains("LedgerWalletMutation.execute(user, operation)"),
                "online takes must go through the wallet lock and publish the committed balance");
        assertTrue(source.contains("EconomyLedger.execute(operation)"), "offline takes must use the ledger");
        assertTrue(source.contains("RconUserLookup.userExists"), "offline takes must report missing users");
        assertTrue(source.contains("new UserCreditsComposer(user)"));
        assertTrue(source.contains("new UserPointsComposer("));
        assertTrue(source.contains("new UserCreditsEvent(user, -amount)"));
        assertTrue(source.contains("new UserPointsEvent(user, -amount, currencyType)"));
        assertTrue(source.contains("catch (EconomyInsufficientFundsException"));
    }
}
