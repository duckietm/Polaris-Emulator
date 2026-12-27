package polaris.hotel.items.interactions.wired.chest;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import polaris.Emulator;
import polaris.WiredPlatform;
import polaris.hotel.earnings.WiredEarnings;
import polaris.hotel.items.ChestPolicy;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.interactions.wired.chest.ContractRequirementEvaluator.Match;
import polaris.hotel.items.interactions.wired.chest.ContractRequirementEvaluator.OfferedItem;
import polaris.hotel.items.interactions.wired.contract.InteractionWiredContract;
import polaris.hotel.items.interactions.wired.contract.InteractionWiredContract.Term;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wired.core.WiredTransactionVariables;
import polaris.messages.outgoing.inventory.InventoryRefreshComposer;
import polaris.messages.outgoing.inventory.RemoveUserItemComposer;
import polaris.messages.outgoing.rooms.items.WiredTradeCancelledComposer;
import polaris.messages.outgoing.rooms.items.WiredTradeCompletedComposer;
import polaris.messages.outgoing.rooms.items.WiredTradeErrorComposer;
import polaris.messages.outgoing.rooms.items.WiredTradeItemsComposer;
import polaris.messages.outgoing.rooms.items.WiredTradeOpenComposer;
import polaris.messages.outgoing.rooms.items.WiredTransactionSuccessComposer;
import polaris.threading.ThreadPooling;

/**
 * The room's open wired trades, one per player, after the official AIR model.
 *
 * <p>A wired trade is how anything goes into a chest: a player's own deposit (the chest window's
 * deposit button) and a contract's payment both open this table. The player puts inventory items on
 * it; credit furni count as coins. Settling moves the offered items into the chests (furni into furni
 * chests, credit furni into coin chests as coins) and hands a contract's reward out of the chests --
 * never from the player's wallet and never out of nothing.
 *
 * <p>Lives on the room for the same reason {@code RoomTradeManager} does: when the room goes away, so
 * must every trade it was holding, and every item on those tables goes back to its owner.
 */
public class WiredTradingManager {
    /** A table opened to fill a chest rather than to satisfy a contract. */
    public static final int CONTRACT_TYPE_CHEST_DEPOSIT = 3;

    private static final String LAYOUT_GENERIC = "generic";

    /** The source label of a failed contract trade on the wired monitor. */
    static final String MONITOR_SOURCE = "contract";

    /** How long a negotiation Cancel Transaction ended waits for its replacement before the window is told. */
    static final long REPLACEMENT_GRACE_MS = 1000L;

    /** AIR {@code trade_error.6}, no funds available: the chests cannot pay what the offer buys. */
    private static final int ERROR_NO_FUNDS = 6;

    private final Room room;
    private final Map<Integer, Negotiation> sessions = new HashMap<>();

    /** Players whose negotiation was cancelled to be replaced, with the reason to send if it is not. */
    private final Map<Integer, Integer> pendingCancels = new HashMap<>();

    /**
     * A session plus what settling it needs: the chests it uses and the reward's text.
     *
     * <p>{@code depositOnly} separates the two reasons a table opens. A contract judges the offer
     * against its rules and moves only what the satisfied rule claims. A deposit judges nothing: the
     * player is filling a chest, so everything they put down goes in.
     *
     * <p>{@code donation} is a payment contract in the official "something (donation)" mode: like a deposit it
     * takes whatever is offered, but it is a contract, so it settles into every chest it may use and fires the
     * transaction triggers.
     *
     * <p>{@code contractIds} are the contract furni the negotiation was started from, which is what
     * Cancel Transaction's "specific contract" matches on.
     */
    private record Negotiation(
            WiredTradingSession session,
            List<InteractionWiredChest> chests,
            InventoryVault vault,
            boolean depositOnly,
            int contractType,
            String rewardText,
            boolean donation,
            List<Integer> contractIds) {}

    public WiredTradingManager(Room room) {
        this.room = room;
    }

    /** The negotiation this player has open, or null. */
    public synchronized WiredTradingSession getSession(User user) {
        Negotiation negotiation =
                user == null ? null : this.sessions.get(user.getUserInfo().getId());
        return negotiation == null ? null : negotiation.session();
    }

    /** The first contract furni the player's negotiation was started from; 0 for none or no negotiation. */
    public synchronized int contractId(User user) {
        Negotiation negotiation =
                user == null ? null : this.sessions.get(user.getUserInfo().getId());
        return negotiation == null ? 0 : firstOf(negotiation.contractIds());
    }

    /** Open a contract trade against one chest. Kept for callers that pass a single chest. */
    public WiredTradingSession open(
            User user,
            ContractRules rules,
            int contractType,
            String rewardText,
            String layoutType,
            int timeoutSeconds,
            InteractionWiredChest chest) {
        return open(
                user,
                rules,
                contractType,
                rewardText,
                layoutType,
                timeoutSeconds,
                chest == null ? List.of() : List.of(chest));
    }

    /**
     * Open a contract trade. A player who is trading already is told so (fail 4) and nothing opens; replacing a trade
     * takes a Cancel Transaction before it ({@link #cancelForReplacement}). AIR: a contract only works with chests that answer wired and are not
     * locked; with none the player is told so (fail 15) and nothing opens.
     */
    public WiredTradingSession open(
            User user,
            ContractRules rules,
            int contractType,
            String rewardText,
            String layoutType,
            int timeoutSeconds,
            List<InteractionWiredChest> chests) {
        return open(
                user,
                rules,
                ContractMultiplier.NONE,
                contractType,
                rewardText,
                layoutType,
                Math.max(1, timeoutSeconds),
                chests,
                List.of());
    }

    /**
     * Open a contract trade that runs {@code multiplier} times ({@code rules} is the contract once),
     * started from {@code contractIds}. A {@code timeoutSeconds} of zero or less never lapses.
     */
    public WiredTradingSession open(
            User user,
            ContractRules rules,
            ContractMultiplier multiplier,
            int contractType,
            String rewardText,
            String layoutType,
            int timeoutSeconds,
            List<InteractionWiredChest> chests,
            Collection<Integer> contractIds) {
        List<InteractionWiredChest> usable = WiredChestPayouts.usable(chests);
        if (usable.isEmpty()) {
            ChestTransactionFailures.send(user, ChestTransactionFailures.NO_OR_LOCKED_CHESTS);
            ChestTransactionFailures.noteOnMonitor(
                    this.room, ChestTransactionFailures.NO_OR_LOCKED_CHESTS, MONITOR_SOURCE, firstOf(contractIds));
            return null;
        }
        return this.start(
                user,
                rules,
                multiplier,
                contractType,
                rewardText,
                layoutType,
                timeoutSeconds,
                usable,
                false,
                false,
                WiredTradeOpenComposer.REQUIREMENT_RULES,
                contractIds);
    }

    /**
     * Open the table for a payment contract in donation mode (AIR {@code PaymentContract} mode 0): the player may
     * offer anything, and everything offered goes into the chests.
     */
    public WiredTradingSession openDonation(
            User user, String receiveText, String layoutType, int timeoutSeconds, List<InteractionWiredChest> chests) {
        return openDonation(user, receiveText, layoutType, Math.max(1, timeoutSeconds), chests, List.of());
    }

    /**
     * A donation started from {@code contractIds}. It takes whatever is offered and has no amounts, so
     * a multiplier has nothing to scale; a {@code timeoutSeconds} of zero or less never lapses.
     */
    public WiredTradingSession openDonation(
            User user,
            String receiveText,
            String layoutType,
            int timeoutSeconds,
            List<InteractionWiredChest> chests,
            Collection<Integer> contractIds) {
        List<InteractionWiredChest> usable = WiredChestPayouts.usable(chests);
        if (usable.isEmpty()) {
            ChestTransactionFailures.send(user, ChestTransactionFailures.NO_OR_LOCKED_CHESTS);
            ChestTransactionFailures.noteOnMonitor(
                    this.room, ChestTransactionFailures.NO_OR_LOCKED_CHESTS, MONITOR_SOURCE, firstOf(contractIds));
            return null;
        }
        return this.start(
                user,
                ContractRules.of(List.of(List.of()), List.of()),
                ContractMultiplier.NONE,
                InteractionWiredContract.TYPE_PAYMENT,
                receiveText,
                layoutType,
                timeoutSeconds,
                usable,
                false,
                true,
                WiredTradeOpenComposer.REQUIREMENT_ANYTHING,
                contractIds);
    }

    /**
     * Open the table for a plain deposit into one chest (AIR start deposit): any coins for a coin
     * chest, any furni for a furni chest, and everything offered goes in.
     */
    public WiredTradingSession openDeposit(User user, InteractionWiredChest chest, int timeoutSeconds) {
        if (chest == null) return null;

        int requirement = chest.chestKind() == ChestStorage.KIND_CURRENCY
                ? WiredTradeOpenComposer.REQUIREMENT_ANY_COINS
                : WiredTradeOpenComposer.REQUIREMENT_ANY_FURNI;
        return this.start(
                user,
                ContractRules.of(List.of(List.of()), List.of()),
                ContractMultiplier.NONE,
                CONTRACT_TYPE_CHEST_DEPOSIT,
                "",
                LAYOUT_GENERIC,
                Math.max(1, timeoutSeconds),
                List.of(chest),
                true,
                false,
                requirement,
                List.of());
    }

    private WiredTradingSession start(
            User user,
            ContractRules rules,
            ContractMultiplier multiplier,
            int contractType,
            String rewardText,
            String layoutType,
            int timeoutSeconds,
            List<InteractionWiredChest> chests,
            boolean depositOnly,
            boolean donation,
            int requirementType,
            Collection<Integer> contractIds) {
        if (user == null || user.getClient() == null || rules == null) return null;

        int userId = user.getUserInfo().getId();
        InventoryVault vault = new InventoryVault(user);
        // Coins are paid with credit furni, so the "wallet" a contract is judged against is the
        // value of the credit furni on the table.
        WiredTradingSession session = new WiredTradingSession(
                rules, multiplier, vault, _ -> vault.heldCredits(), timeoutSeconds, System.currentTimeMillis());
        // A deposit or a donation takes anything; a contract's table no more than the contract asks.
        if (depositOnly || donation) session.openTable();
        Negotiation negotiation = new Negotiation(
                session,
                List.copyOf(chests),
                vault,
                depositOnly,
                contractType,
                rewardText,
                donation,
                contractIds == null ? List.of() : List.copyOf(contractIds));

        // The previous negotiation is looked at before the manager's lock is taken: this waits for a settlement that
        // may be running, and that settlement needs the manager's lock to finish.
        boolean replaced = false;
        boolean opened = false;
        while (!opened) {
            if (depositOnly && isOwnDeposit(getNegotiation(user))) replaced |= closeQuietly(user);
            if (this.staysOpen(user)) {
                ChestTransactionFailures.send(user, ChestTransactionFailures.ALREADY_TRADING);
                return null;
            }
            synchronized (this) {
                if (this.sessions.putIfAbsent(userId, negotiation) == null) {
                    opened = true;
                    // A negotiation Cancel Transaction ended to be replaced counts as the previous trade: the window
                    // keeps open and takes the new requirements.
                    replaced |= this.pendingCancels.remove(userId) != null;
                }
            }
        }

        user.getClient()
                .sendResponse(new WiredTradeOpenComposer(
                        requirementType,
                        rewardText,
                        layoutType,
                        !depositOnly,
                        replaced,
                        timeoutSeconds,
                        rules,
                        session.getMultiplier()));
        pushState(user, session);
        this.scheduleTimeout(user, session, timeoutSeconds);
        return session;
    }

    /**
     * AIR "cancel a trade automatically on timeout": a contract negotiation or a chest deposit with a timeout ends
     * when it lapses, not only when a late confirmation arrives.
     */
    private void scheduleTimeout(User user, WiredTradingSession session, int timeoutSeconds) {
        if (timeoutSeconds <= 0) return;
        ThreadPooling threading = Emulator.getThreading();
        if (threading == null) return;
        threading.run(() -> this.expire(user, session, System.currentTimeMillis()), timeoutSeconds * 1000L + 250L);
    }

    /**
     * End the player's negotiation with the timeout reason when it is still {@code session} and has
     * lapsed by {@code nowMillis}. One replaced, settled or cancelled in the meantime is left alone.
     *
     * @return true when it was ended
     */
    public boolean expire(User user, WiredTradingSession session, long nowMillis) {
        Negotiation negotiation = getNegotiation(user);
        if (negotiation == null || negotiation.session() != session || !session.hasExpired(nowMillis)) return false;

        cancel(user, WiredTradingSession.FAILURE_TIMEOUT);
        return true;
    }

    /**
     * Cancel Transaction: end the player's running contract negotiation with the official "trade
     * cancelled" reason. With {@code contractIds} only a negotiation started from one of those
     * contracts ends (match criteria 0); null ends any (1). A plain chest deposit is the player's own
     * and is left alone.
     *
     * @return true when a negotiation was ended
     */
    public boolean cancelRunning(User user, Collection<Integer> contractIds) {
        Negotiation negotiation = getNegotiation(user);
        if (negotiation == null || negotiation.depositOnly()) return false;
        if (contractIds != null && !startedFromAny(negotiation, contractIds)) return false;

        cancelWithReason(user, ChestTransactionFailures.TRADE_CANCELLED);
        return true;
    }

    /**
     * Cancel Transaction with an Initiate Transaction stacked on top of it (AIR {@code
     * wiredfurni.params.cancel_transaction.usage_info}: the running transaction is replaced without refreshing the
     * trade window). Ends the negotiation as {@link #cancelRunning} does -- the offer goes back and the failure
     * triggers fire -- but holds back the "trade cancelled" message: the negotiation opened next for the player is
     * sent as overriding the previous trade (AIR {@code WiredTradingModel.onWiredTradeInitiate} then swaps the
     * requirements in the open window and highlights them). When nothing replaces it, {@link #flushReplacement}
     * sends the held message, and so does a short timer as the last resort.
     *
     * @return true when a negotiation was ended
     */
    public boolean cancelForReplacement(User user, Collection<Integer> contractIds) {
        Negotiation negotiation = getNegotiation(user);
        if (negotiation == null || negotiation.depositOnly()) return false;
        if (contractIds != null && !startedFromAny(negotiation, contractIds)) return false;

        int userId = user.getUserInfo().getId();
        synchronized (negotiation.session()) {
            synchronized (this) {
                if (this.sessions.get(userId) != negotiation) return false;
                this.sessions.remove(userId);
                this.pendingCancels.put(userId, ChestTransactionFailures.TRADE_CANCELLED);
            }
            returnHeldItems(user, negotiation.session());
        }
        raiseFailure(user, negotiation, ChestTransactionFailures.TRADE_CANCELLED);

        ThreadPooling threading = WiredPlatform.threading();
        if (threading != null) threading.run(() -> this.flushReplacement(user), REPLACEMENT_GRACE_MS);
        return true;
    }

    /**
     * Send the "trade cancelled" message {@link #cancelForReplacement} held back, when no negotiation replaced the
     * cancelled one.
     *
     * @return true when the message was sent
     */
    public boolean flushReplacement(User user) {
        if (user == null) return false;

        Integer reason;
        synchronized (this) {
            reason = this.pendingCancels.remove(user.getUserInfo().getId());
        }
        if (reason == null) return false;

        if (user.getClient() != null) user.getClient().sendResponse(new WiredTradeCancelledComposer(reason));
        return true;
    }

    /** Whether a cancelled negotiation of the player is waiting to be replaced. */
    public synchronized boolean awaitsReplacement(User user) {
        return user != null
                && this.pendingCancels.containsKey(user.getUserInfo().getId());
    }

    private static boolean startedFromAny(Negotiation negotiation, Collection<Integer> contractIds) {
        for (Integer id : negotiation.contractIds()) {
            if (contractIds.contains(id)) return true;
        }
        return false;
    }

    /**
     * Put items on the table or take them off. Items that may not be offered here are refused with
     * the official trade error (0 not a valid item, 1 too many items, 2 too many kinds, 4 the requirements
     * are already met, 5 more than the contract asks, 9 more than the chest holds).
     *
     * @return how many items moved
     */
    public int offer(User user, List<Integer> itemIds, boolean remove) {
        Negotiation negotiation = getNegotiation(user);
        if (negotiation == null || itemIds == null || itemIds.isEmpty()) return 0;

        WiredTradingSession session = negotiation.session();
        if (remove) return session.withdrawItems(itemIds);

        List<Integer> allowed = new ArrayList<>();
        List<OfferedItem> pending = new ArrayList<>();
        int error = -1;
        int already = session.getOfferedItems().size();
        Set<String> kinds = new HashSet<>();
        for (UserItem held : negotiation.vault().heldItems()) kinds.add(tableKind(held));
        for (Integer itemId : itemIds) {
            if (itemId == null) continue;
            UserItem item = user.getInventory().getItemsComponent().getUserItem(itemId);
            if (item == null || !acceptable(negotiation, item)) {
                error = WiredTradeErrorComposer.INVALID_ITEM;
                continue;
            }
            if (already + allowed.size() >= WiredTradingSession.MAX_OFFERED_ITEMS) {
                error = WiredTradeErrorComposer.TOO_MANY_ITEMS;
                break;
            }
            String kind = tableKind(item);
            if (!kinds.contains(kind) && kinds.size() >= WiredTradingSession.MAX_OFFERED_TYPES) {
                error = WiredTradeErrorComposer.TOO_MANY_DIFFERENT_ITEMS;
                continue;
            }
            if (negotiation.depositOnly()
                    && exceedsDepositRoom(negotiation, already + allowed.size() + 1, pending, item)) {
                error = WiredTradeErrorComposer.EXCEEDS_CAPACITY;
                break;
            }
            OfferedItem described = negotiation.vault().describe(itemId);
            int refusal = session.offerRefusal(pending, described);
            if (refusal == WiredTradingSession.OFFER_ALREADY_MET) {
                error = WiredTradeErrorComposer.ALREADY_MET;
                break;
            }
            if (refusal == WiredTradingSession.OFFER_EXCEEDS) {
                error = WiredTradeErrorComposer.EXCEEDS_REQUIREMENTS;
                continue;
            }
            kinds.add(kind);
            allowed.add(itemId);
            pending.add(described);
        }

        if (error >= 0 && user.getClient() != null) {
            user.getClient().sendResponse(new WiredTradeErrorComposer(error));
        }
        return allowed.isEmpty() ? 0 : session.offerItems(allowed);
    }

    /**
     * The slot an item takes on the table, as the client groups them: one per furni type (a poster per
     * poster), and one of its own for furni that does not stack or is limited.
     */
    static String tableKind(UserItem item) {
        if (item.getBaseItem() == null || !item.getBaseItem().allowInventoryStack() || item.isLimited()) {
            return "item:" + item.getId();
        }
        boolean wall = item.getBaseItem().getType() == FurnitureType.WALL;
        String kind = (wall ? "I" : "S") + item.getBaseItem().getId();
        return wall && "poster".equals(item.getBaseItem().getName()) ? kind + ":" + item.getExtradata() : kind;
    }

    /** A coin chest takes credit furni only; furni chests and contracts take any storable furni. */
    private static boolean acceptable(Negotiation negotiation, UserItem item) {
        boolean credit = ChestAirWire.creditValue(item) > 0;
        if (negotiation.depositOnly()) {
            InteractionWiredChest chest = negotiation.chests().getFirst();
            if (chest.chestKind() == ChestStorage.KIND_CURRENCY) return credit && InteractionWiredChest.canStore(item);
        }
        return InteractionWiredChest.canStore(item);
    }

    /** {@code pending} are the items of the same packet already let through, whose coins are not on the table yet. */
    private static boolean exceedsDepositRoom(
            Negotiation negotiation, int count, List<OfferedItem> pending, UserItem next) {
        InteractionWiredChest chest = negotiation.chests().getFirst();
        ChestStorage storage = chest.getContents();
        if (chest.chestKind() == ChestStorage.KIND_FURNI) {
            return storage.furniItemCount() + count > storage.getCapacity();
        }
        long coins = (long) negotiation.vault().heldCredits() + ChestAirWire.creditValue(next);
        for (OfferedItem item : pending) coins += item.creditValue();
        return storage.getCoins() + coins > storage.getCapacity();
    }

    /** Whether the chests the negotiation may still use hold all of {@code reward} now; checked again at the confirm. */
    private boolean coversReward(Negotiation negotiation, List<Term> reward) {
        if (reward.isEmpty()) return true;
        List<InteractionWiredChest> chests = this.usableHere(negotiation);
        return WiredChestPayouts.holding(
                chests, () -> WiredChestPayouts.coverFailure(chests, reward) == ChestTransactionFailures.NONE);
    }

    /**
     * Push the table back to the player: both sides and whether it can be accepted. An offer that meets the contract
     * while the chests cannot pay its reward is not acceptable, and the player is told so (trade error 6).
     */
    public void pushState(User user, WiredTradingSession session) {
        if (user == null || user.getClient() == null || session == null) return;

        Negotiation negotiation = getNegotiation(user);
        List<UserItem> offered =
                negotiation == null ? List.of() : negotiation.vault().heldItems();
        int credits = negotiation == null ? 0 : negotiation.vault().heldCredits();

        // The reward as it would be paid now: the contract times the multiplier or the offer's count.
        List<Term> reward = session.effectiveRules().getRule();
        List<ChestFurniStoredItem> rewardFurni = negotiation == null || negotiation.depositOnly()
                ? List.of()
                : WiredChestPayouts.preview(negotiation.chests(), reward);
        boolean plainTable = negotiation != null && (negotiation.depositOnly() || negotiation.donation());
        boolean canAccept = plainTable ? !session.getOfferedItems().isEmpty() : session.canAccept();
        if (canAccept && !plainTable && negotiation != null && !this.coversReward(negotiation, reward)) {
            canAccept = false;
            session.withdrawAcceptance();
            user.getClient().sendResponse(new WiredTradeErrorComposer(ERROR_NO_FUNDS));
        }
        // AIR reads the extra as the "met N times" count of the two multiplier modes.
        int extra = plainTable || session.getMultiplier().mode() == ContractMultiplier.MODE_NORMAL
                ? (canAccept ? 1 : 0)
                : session.timesMet();

        user.getClient()
                .sendResponse(new WiredTradeItemsComposer(
                        user.getUserInfo().getId(),
                        offered,
                        credits,
                        rewardFurni,
                        WiredChestPayouts.coins(reward),
                        canAccept,
                        extra));
    }

    /**
     * The player left the room: whatever they had on a wired table goes back to them and the window closes ("trade
     * cancelled"); a contract's transaction failed triggers fire. Without this a negotiation without a timeout (the
     * Initiate Transaction default) held the offer until the room unloaded.
     */
    public void leftRoom(User user) {
        if (user == null) return;
        synchronized (this) {
            this.pendingCancels.remove(user.getUserInfo().getId());
        }
        cancel(user, WiredTradingSession.FAILURE_LEFT_ROOM);
    }

    /** End a negotiation, hand back what it held, and tell the player why (AIR reason). */
    public void cancel(User user, int failureId) {
        Negotiation negotiation = getNegotiation(user);
        if (!end(user, negotiation)) return;

        if (user.getClient() != null) {
            user.getClient()
                    .sendResponse(new WiredTradeCancelledComposer(ChestTransactionFailures.fromSession(failureId)));
        }

        if (!negotiation.depositOnly()) {
            ChestTransactionFailures.noteOnMonitor(
                    this.room,
                    ChestTransactionFailures.fromSession(failureId),
                    MONITOR_SOURCE,
                    firstOf(negotiation.contractIds()));
            raiseFailure(user, negotiation, ChestTransactionFailures.fromSession(failureId));
        }
    }

    /** End a negotiation that settled. The items it consumed are gone by then, by design. */
    public void complete(User user) {
        complete(user, -1, null);
    }

    /**
     * {@code totals} is what the transaction moved, for {@code @event.transaction_complete.*}; null for a deposit, which
     * fires nothing.
     */
    private void complete(User user, int successType, WiredEvent.TransactionTotals totals) {
        Negotiation negotiation = getNegotiation(user);
        if (!end(user, negotiation)) return;

        if (user.getClient() != null) {
            user.getClient().sendResponse(new WiredTradeCompletedComposer());
            if (successType >= 0) user.getClient().sendResponse(new WiredTransactionSuccessComposer(successType));
        }

        if (!negotiation.depositOnly()) {
            raise(user, negotiation, WiredEvent.Type.TRANSACTION_COMPLETE, ChestTransactionFailures.NONE, totals);
        }
    }

    /**
     * The player confirmed. Judge the offer one last time, move what the satisfied rule claims and
     * hand out the reward, and close either way.
     *
     * <p>Everything is checked before anything moves, while every chest involved is held, and a plan
     * that cannot be met refuses rather than half-executing: the player must never pay into a reward
     * the chests ran out of.
     *
     * @return true when the exchange happened
     */
    public boolean settle(User user, long nowMillis) {
        Negotiation negotiation = getNegotiation(user);
        if (negotiation == null) return false;

        // The session's lock is the one its close() takes to hand the table back: held for the whole settlement,
        // a timeout or a departure on another thread cannot give an item back between its deposit into a chest
        // and its release from the table, which left it both in the chest and in the inventory. Session before
        // vault, the order close() itself uses.
        synchronized (negotiation.session()) {
            if (getNegotiation(user) != negotiation) return false;
            return settleHeld(user, negotiation, nowMillis);
        }
    }

    private boolean settleHeld(User user, Negotiation negotiation, long nowMillis) {
        // A trade lock given while the window was open counts at the confirm, as in the room trade.
        if (user.getUserStats() != null && !user.getUserStats().allowTrade()) {
            cancel(user, ChestTransactionFailures.USER_CANT_TRADE);
            return false;
        }

        WiredTradingSession.Confirmation confirmation = negotiation.session().confirm(nowMillis);
        if (negotiation.depositOnly()) {
            if (!confirmation.settled() && confirmation.failureId() != WiredTradingSession.FAILURE_REQUIREMENTS) {
                cancel(user, confirmation.failureId());
                return false;
            }
            return settleDeposit(user, negotiation);
        }

        if (negotiation.donation()) {
            if (!confirmation.settled()) {
                cancel(user, confirmation.failureId());
                return false;
            }
            return !this.refusesOwners(user, negotiation) && settleDonation(user, negotiation);
        }

        if (!confirmation.settled()) {
            cancel(user, confirmation.failureId());
            return false;
        }
        if (this.refusesOwners(user, negotiation)) return false;

        // The contract as many times over as the confirmation settled: the price, the reward and the
        // chest checks all use the multiplied amounts.
        Match match = confirmation.match();
        ContractRules settled =
                negotiation.session().getRules().times(negotiation.session().settledTimes());
        List<Term> paidRule = settled.giveRules().get(match.ruleIndex());
        List<Term> reward = settled.getRule();
        List<InteractionWiredChest> chests = this.usableHere(negotiation);
        WiredEvent.TransactionTotals[] totals = {null};
        ChestOverflow overflow = new ChestOverflow();

        int method = reward.isEmpty()
                ? ChestTransactionLog.METHOD_CONTRACT_PAYMENT
                : ChestTransactionLog.METHOD_CONTRACT_TRADE;
        int failure = this.logged(
                negotiation,
                method,
                () -> WiredChestPayouts.holding(chests, () -> {
                    if (chests.isEmpty()) return ChestTransactionFailures.NO_OR_LOCKED_CHESTS;

                    int cover = WiredChestPayouts.coverFailure(chests, reward);
                    if (cover != ChestTransactionFailures.NONE) return cover;

                    // What pays: the furni the rule matched, plus enough credit furni for its coins.
                    List<UserItem> furniPayment = new ArrayList<>();
                    for (Integer itemId : match.consumedItemIds()) {
                        UserItem item = negotiation.vault().peek(itemId);
                        // The negotiation ended since the confirmation (timeout, cancel, leaving) and handed the table
                        // back.
                        if (item == null) return ChestTransactionFailures.TRADE_CANCELLED;
                        furniPayment.add(item);
                    }
                    List<UserItem> creditPayment = pickCredits(
                            negotiation.vault().heldItems(),
                            match.consumedItemIds(),
                            WiredChestPayouts.coins(paidRule));
                    if (creditPayment == null) return ChestTransactionFailures.INSUFFICIENT_FUNDS;

                    int storageFailure = storeFailure(chests, furniPayment, creditPayment);
                    if (storageFailure != ChestTransactionFailures.NONE) return storageFailure;

                    Payment completedPayment = pay(user, negotiation, chests, furniPayment, creditPayment, overflow);

                    // Paid in part (a chest or the database refused some of it): the reward used to be handed out
                    // anyway, and what was not taken went back to the player when the table closed. Now what
                    // reached a chest comes back too, and nothing is given.
                    if (completedPayment.consumed().size() != furniPayment.size() + creditPayment.size()) {
                        this.refundDeposits(user, completedPayment);
                        return ChestTransactionFailures.TRADE_CANCELLED;
                    }
                    WiredTradingSession session = negotiation.session();
                    session.consume(completedPayment.consumed());

                    List<Term> given =
                            WiredChestPayouts.give(user, this.room, chests, reward, this.earningsCategory(negotiation));
                    totals[0] = WiredTransactionVariables.totals(
                            session.settledTimes(), furniPayment.size(), coinsOf(creditPayment), given);
                    return ChestTransactionFailures.NONE;
                }));

        if (failure != ChestTransactionFailures.NONE) {
            cancelWithReason(user, failure);
            return false;
        }
        overflow.settle(this.room);

        complete(
                user,
                reward.isEmpty()
                        ? WiredTransactionSuccessComposer.TYPE_PAYMENT
                        : WiredTransactionSuccessComposer.TYPE_TRADE,
                totals[0]);
        return true;
    }

    /** A trade lock the owner of a chest got while the window was open counts at the confirm too. */
    private boolean refusesOwners(User user, Negotiation negotiation) {
        if (!ChestPolicy.refusesOwnersOf(this.usableHere(negotiation))) return false;
        cancelWithReason(user, ChestTransactionFailures.CHEST_OWNER_CANT_TRADE);
        return true;
    }

    /**
     * The earnings window row the reward's credits land in: the earnings category of the first reward contract the
     * negotiation started from (AIR {@code RewardContract}), else games.
     */
    private int earningsCategory(Negotiation negotiation) {
        if (this.room != null) {
            for (Integer id : negotiation.contractIds()) {
                if (this.room.getUserItem(id) instanceof InteractionWiredContract contract
                        && contract.contractType() == InteractionWiredContract.TYPE_REWARD) {
                    return contract.getRewardCategory();
                }
            }
        }
        return WiredEarnings.CATEGORY_GAMES;
    }

    /**
     * The credit furni on the table that pay {@code coins}: all of them, worth exactly that. The table never holds more
     * than the contract asks (trade error 5) and only settles when it is the price exactly, so a 50 credit furni never
     * pays a 30 coin price. Null when they are not worth exactly {@code coins}.
     */
    static List<UserItem> pickCredits(List<UserItem> held, List<Integer> exclude, int coins) {
        List<UserItem> credits = new ArrayList<>();
        long worth = 0;
        for (UserItem item : held) {
            int value = ChestAirWire.creditValue(item);
            if (!exclude.contains(item.getId()) && value > 0) {
                credits.add(item);
                worth += value;
            }
        }
        return worth == Math.max(0, coins) ? credits : null;
    }

    /**
     * Whether the chests can take a payment; {@link ChestTransactionFailures#NONE} when they do. A full chest passes the
     * rest on to its owner ({@link ChestOverflow}), so only a missing chest, or coins that cannot reach the owner,
     * refuse it.
     */
    private static int storeFailure(List<InteractionWiredChest> chests, List<UserItem> furni, List<UserItem> credits) {
        InteractionWiredChest coinChest = firstOfKind(chests, ChestStorage.KIND_CURRENCY);
        long coins = credits.stream().mapToLong(ChestAirWire::creditValue).sum();
        if ((!furni.isEmpty() && firstOfKind(chests, ChestStorage.KIND_FURNI) == null)
                || (coins > 0 && coinChest == null)) {
            return ChestTransactionFailures.NO_OR_LOCKED_CHESTS;
        }
        if (coins == 0) return ChestTransactionFailures.NONE;
        long coinRoom = 0;
        for (InteractionWiredChest chest : chests) {
            if (chest.chestKind() == ChestStorage.KIND_CURRENCY) coinRoom += coinRoom(chest);
        }
        if (coins > coinRoom && !ChestOverflow.canPassCoins(coinChest)) return ChestTransactionFailures.CHEST_FULL;
        return ChestTransactionFailures.NONE;
    }

    private static InteractionWiredChest firstOfKind(List<InteractionWiredChest> chests, int kind) {
        for (InteractionWiredChest chest : chests) if (chest.chestKind() == kind) return chest;
        return null;
    }

    private static int coinRoom(InteractionWiredChest chest) {
        return Math.max(
                0, chest.getContents().getCapacity() - chest.getContents().getCoins());
    }

    /** What a payment moved: every item id that left the table, and the furni ids each chest took. */
    record Payment(List<Integer> consumed, Map<InteractionWiredChest, List<Integer>> furniByChest) {}

    /** Gives back the furni a partly paid contract left in its chests. */
    private void refundDeposits(User user, Payment payment) {
        for (Map.Entry<InteractionWiredChest, List<Integer>> deposit :
                payment.furniByChest().entrySet()) {
            List<Integer> ids = deposit.getValue();
            ChestWithdrawals.furni(
                    user,
                    deposit.getKey(),
                    this.room,
                    storage -> storage.removeFurniByInventoryIds(ids),
                    ChestTransactionLog.SOURCE_USER);
        }
    }

    /**
     * Move a payment off the table into the chests. The credit furni are redeemed last and only once all
     * the furni went in, so a partial payment never leaves coins behind that cannot be handed back.
     */
    private Payment pay(
            User user,
            Negotiation negotiation,
            List<InteractionWiredChest> chests,
            List<UserItem> furni,
            List<UserItem> credits,
            ChestOverflow overflow) {
        List<Integer> consumed = new ArrayList<>();
        Map<InteractionWiredChest, List<Integer>> furniByChest = new LinkedHashMap<>();

        List<UserItem> remaining = new ArrayList<>(furni);
        for (InteractionWiredChest chest : chests) {
            if (remaining.isEmpty()) break;
            if (chest.chestKind() != ChestStorage.KIND_FURNI) continue;
            this.payFurni(user, negotiation, chest, remaining, true, consumed, furniByChest);
        }
        if (!remaining.isEmpty()) {
            InteractionWiredChest full = firstOfKind(chests, ChestStorage.KIND_FURNI);
            if (full != null) {
                overflow.furni(full, this.payFurni(user, negotiation, full, remaining, false, consumed, furniByChest));
            }
        }

        int coins = credits.stream().mapToInt(ChestAirWire::creditValue).sum();
        if (coins > 0 && remaining.isEmpty()) {
            if (this.payCoins(user, chests, credits, coins, overflow)) {
                for (UserItem item : credits) {
                    negotiation.vault().release(item.getId());
                    consumed.add(item.getId());
                }
            }
        }
        return new Payment(consumed, furniByChest);
    }

    /** Moves what the chest accepts of {@code remaining} off the table into it; the ids it took. */
    private List<Integer> payFurni(
            User user,
            Negotiation negotiation,
            InteractionWiredChest chest,
            List<UserItem> remaining,
            boolean withinCapacity,
            List<Integer> consumed,
            Map<InteractionWiredChest, List<Integer>> furniByChest) {
        List<UserItem> accepted = chest.depositFurni(user.getUserInfo().getId(), remaining, withinCapacity);
        List<Integer> ids = new ArrayList<>();
        for (UserItem item : accepted) {
            negotiation.vault().release(item.getId());
            ids.add(item.getId());
        }
        if (ids.isEmpty()) return ids;
        consumed.addAll(ids);
        furniByChest.computeIfAbsent(chest, _ -> new ArrayList<>()).addAll(ids);
        remaining.removeAll(accepted);
        this.afterDeposit(chest, user, accepted.size(), 0, accepted);
        return ids;
    }

    /**
     * Redeems the credit furni into the first coin chest that holds all their coins. When none does, the first one
     * takes them and shares what is past its capacity with the others; the rest is the owner's.
     */
    private boolean payCoins(
            User user, List<InteractionWiredChest> chests, List<UserItem> credits, int coins, ChestOverflow overflow) {
        int userId = user.getUserInfo().getId();
        for (InteractionWiredChest chest : chests) {
            if (chest.chestKind() != ChestStorage.KIND_CURRENCY) continue;
            if (chest.redeemCreditFurni(userId, credits, coins)) {
                this.afterDeposit(chest, user, 0, coins, List.of());
                return true;
            }
        }

        InteractionWiredChest first = firstOfKind(chests, ChestStorage.KIND_CURRENCY);
        if (first == null) return false;
        int past = coins - coinRoom(first);
        if (past <= 0 || !first.redeemCreditFurni(userId, credits, coins, false)) return false;
        int kept = coins;
        for (InteractionWiredChest chest : chests) {
            if (past <= 0) break;
            if (chest == first || chest.chestKind() != ChestStorage.KIND_CURRENCY) continue;
            int moved = first.takeCoins(Math.min(past, coinRoom(chest)));
            if (moved <= 0) continue;
            int accepted = chest.addCoins(moved);
            if (accepted < moved) first.returnCoins(moved - accepted);
            if (accepted <= 0) continue;
            past -= accepted;
            kept -= accepted;
            this.afterDeposit(chest, user, 0, accepted, List.of());
        }
        if (kept > 0) this.afterDeposit(first, user, 0, kept, List.of());
        if (past > 0) overflow.coins(first, past);
        return true;
    }

    /**
     * Move everything on the table into the deposit's chest: furni into a furni chest, credit furni
     * into a coin chest as coins. What a full chest refuses goes back to the player.
     */
    private boolean settleDeposit(User user, Negotiation negotiation) {
        InteractionWiredChest chest = negotiation.chests().getFirst();
        if (!this.isInRoom(chest)) {
            cancelWithReason(user, ChestTransactionFailures.CHEST_NOT_IN_ROOM);
            return false;
        }
        List<UserItem> offered = negotiation.vault().heldItems();
        if (offered.isEmpty()) {
            cancelWithReason(user, ChestTransactionFailures.EMPTY);
            return false;
        }

        int userId = user.getUserInfo().getId();
        List<Integer> consumed = new ArrayList<>();
        if (chest.chestKind() == ChestStorage.KIND_FURNI) {
            List<UserItem> accepted = chest.depositFurni(userId, offered);
            for (UserItem item : accepted) {
                negotiation.vault().release(item.getId());
                consumed.add(item.getId());
            }
            if (!accepted.isEmpty()) this.afterDeposit(chest, user, accepted.size(), 0, accepted);
        } else {
            int coins = offered.stream().mapToInt(ChestAirWire::creditValue).sum();
            if (chest.redeemCreditFurni(userId, offered, coins)) {
                for (UserItem item : offered) {
                    negotiation.vault().release(item.getId());
                    consumed.add(item.getId());
                }
                this.afterDeposit(chest, user, 0, coins, List.of());
            }
        }

        if (consumed.isEmpty()) {
            cancelWithReason(user, ChestTransactionFailures.CHEST_FULL);
            return false;
        }

        negotiation.session().consume(consumed);
        complete(user, WiredTransactionSuccessComposer.TYPE_DEPOSIT, null);
        return true;
    }

    /**
     * Move everything on a donation's table into its chests: furni into the furni chests, credit furni into a coin
     * chest as coins. Unlike a deposit nothing is handed back: what the chests cannot keep goes on to their owner
     * ({@link ChestOverflow}).
     */
    private boolean settleDonation(User user, Negotiation negotiation) {
        List<UserItem> offered = negotiation.vault().heldItems();
        if (offered.isEmpty()) {
            cancelWithReason(user, ChestTransactionFailures.EMPTY);
            return false;
        }

        List<UserItem> credits = new ArrayList<>();
        List<UserItem> furni = new ArrayList<>();
        for (UserItem item : offered) (ChestAirWire.creditValue(item) > 0 ? credits : furni).add(item);

        List<InteractionWiredChest> chests = this.usableHere(negotiation);
        ChestOverflow overflow = new ChestOverflow();
        int failure = this.logged(
                negotiation,
                ChestTransactionLog.METHOD_CONTRACT_PAYMENT,
                () -> WiredChestPayouts.holding(chests, () -> {
                    if (chests.isEmpty()) return ChestTransactionFailures.NO_OR_LOCKED_CHESTS;

                    int full = storeFailure(chests, furni, credits);
                    if (full != ChestTransactionFailures.NONE) return full;

                    negotiation
                            .session()
                            .consume(pay(user, negotiation, chests, furni, credits, overflow)
                                    .consumed());
                    return ChestTransactionFailures.NONE;
                }));

        if (failure != ChestTransactionFailures.NONE) {
            cancelWithReason(user, failure);
            return false;
        }
        overflow.settle(this.room);

        complete(
                user,
                WiredTransactionSuccessComposer.TYPE_PAYMENT,
                WiredTransactionVariables.totals(1, furni.size(), coinsOf(credits), List.of()));
        return true;
    }

    /**
     * What a contract moves in and out of its chests is one line in the transaction log, with the contract's id
     * and the multiplier it settled at.
     */
    private int logged(Negotiation negotiation, int method, java.util.function.IntSupplier settlement) {
        String info = ChestTransactionLog.contractInfo(
                firstOf(negotiation.contractIds()), negotiation.session().settledTimes());
        try (ChestTransactionLog.Scope _ = ChestTransactionLog.begin(method, info)) {
            return settlement.getAsInt();
        }
    }

    /** The coins a set of credit furni is worth. */
    private static int coinsOf(List<UserItem> credits) {
        long coins = 0;
        for (UserItem item : credits) coins += ChestAirWire.creditValue(item);
        return (int) Math.min(coins, Integer.MAX_VALUE);
    }

    /** Logs, notifications, open windows and the furni's look after something went into a chest. */
    private void afterDeposit(InteractionWiredChest chest, User user, int furni, int coins, List<UserItem> items) {
        int amount = coins > 0 ? coins : furni;
        int storedNow = chest.chestKind() == ChestStorage.KIND_FURNI
                ? chest.getContents().furniItemCount()
                : chest.getContents().getCoins();

        List<ChestFurniStoredItem> rows = new ArrayList<>();
        for (UserItem item : items) {
            for (ChestFurniStoredItem row : chest.getContents().furniItems()) {
                if (row.inventoryId == item.getId()) rows.add(row);
            }
        }

        chest.getContents()
                .addLog(new ChestStorage.LogEntry(
                        "deposit",
                        System.currentTimeMillis(),
                        user.getUserInfo().getUsername(),
                        0,
                        amount));
        ChestTransactionLog.record(
                chest.getRoomId(),
                chest.getId(),
                chest.chestKind(),
                ChestTransactionLog.TYPE_DEPOSIT,
                ChestTransactionLog.SOURCE_USER,
                user,
                coins > 0 ? ChestStorage.COINS_TYPE : -1,
                0,
                amount,
                coins > 0 ? null : rows);

        if (user.getClient() != null) {
            for (UserItem item : items)
                user.getClient().sendResponse(new RemoveUserItemComposer(item.getGiftAdjustedId()));
            user.getClient().sendResponse(new InventoryRefreshComposer());
        }

        chest.notifyViewers(this.room, List.of(), rows);
        chest.persistContents(this.room);
        ChestNotifications.donation(chest, this.room, user, amount);
        ChestNotifications.afterChange(chest, this.room, storedNow - amount, storedNow);
    }

    private void cancelWithReason(User user, int airReason) {
        Negotiation negotiation = getNegotiation(user);
        if (!end(user, negotiation)) return;

        if (user.getClient() != null) {
            user.getClient().sendResponse(new WiredTradeCancelledComposer(airReason));
        }
        if (!negotiation.depositOnly()) {
            ChestTransactionFailures.noteOnMonitor(
                    this.room, airReason, MONITOR_SOURCE, firstOf(negotiation.contractIds()));
            raiseFailure(user, negotiation, airReason);
        }
    }

    /** The first contract a negotiation started from, for the monitor's detail line; 0 without one. */
    private static int firstOf(Collection<Integer> contractIds) {
        if (contractIds == null) return 0;
        for (Integer id : contractIds) {
            if (id != null) return id;
        }
        return 0;
    }

    /** The negotiation's chests that wired may still use and that are still in this room. */
    private List<InteractionWiredChest> usableHere(Negotiation negotiation) {
        List<InteractionWiredChest> chests = WiredChestPayouts.usable(negotiation.chests());
        chests.removeIf(chest -> !this.isInRoom(chest));
        return chests;
    }

    /** A chest picked up while a window was open is no longer a place to pay into or take a reward from. */
    private boolean isInRoom(InteractionWiredChest chest) {
        return this.room == null || chest.getRoomId() == this.room.getId();
    }

    private synchronized Negotiation getNegotiation(User user) {
        return user == null ? null : this.sessions.get(user.getUserInfo().getId());
    }

    /** TRANSACTION_FAIL with its reason, for {@code @event.transaction_failed.reason}. */
    private void raiseFailure(User user, Negotiation negotiation, int reason) {
        this.raise(user, negotiation, WiredEvent.Type.TRANSACTION_FAIL, reason, null);
    }

    /**
     * Fire the room's transaction triggers for how a contract trade ended. A negotiated contract does
     * not settle until the player confirms or walks away, so the triggers fire from here. The contract is the
     * triggering furni, which is what the triggers' picks are compared with.
     */
    private void raise(
            User user,
            Negotiation negotiation,
            WiredEvent.Type type,
            int failureReason,
            WiredEvent.TransactionTotals totals) {
        if (this.room == null || user == null) return;

        WiredEvent.Builder builder = WiredEvent.builder(type, this.room)
                .transactionFailureReason(failureReason)
                .transactionTotals(totals);
        if (user.getRoomUnit() != null) builder.actor(user.getRoomUnit());
        UserItem contract = this.room.getUserItem(firstOf(negotiation.contractIds()));
        if (contract != null) builder.sourceItem(contract);

        WiredManager.dispatchEffectTriggeredEvent(builder.build());
    }

    /** Drop every negotiation, handing every held item back. Called when the room lets go. */
    public void dispose() {
        Map<Integer, Negotiation> open;
        List<Integer> awaiting;
        synchronized (this) {
            open = new HashMap<>(this.sessions);
            this.sessions.clear();
            awaiting = new ArrayList<>(this.pendingCancels.keySet());
            this.pendingCancels.clear();
        }

        for (Integer userId : awaiting) {
            User user = this.room == null ? null : this.room.getUser(userId);
            if (user != null && user.getClient() != null && !open.containsKey(userId)) {
                user.getClient()
                        .sendResponse(new WiredTradeCancelledComposer(ChestTransactionFailures.TRADE_CANCELLED));
            }
        }

        for (Map.Entry<Integer, Negotiation> entry : open.entrySet()) {
            User user = this.room == null ? null : this.room.getUser(entry.getKey());
            returnHeldItems(user, entry.getValue().session());

            if (user != null && user.getClient() != null) {
                user.getClient()
                        .sendResponse(new WiredTradeCancelledComposer(ChestTransactionFailures.TRADE_CANCELLED));
            }
        }
    }

    /**
     * Close without telling anyone — used when a new negotiation replaces an old one, where the open
     * packet that follows is the message.
     */
    /** Whether the player's negotiation is still there once a settlement of it that may be running has finished. */
    private boolean staysOpen(User user) {
        Negotiation current = getNegotiation(user);
        if (current == null) return false;
        synchronized (current.session()) {
            return getNegotiation(user) == current;
        }
    }

    private static boolean isOwnDeposit(Negotiation negotiation) {
        return negotiation != null && negotiation.depositOnly();
    }

    private boolean closeQuietly(User user) {
        return end(user, getNegotiation(user));
    }

    /**
     * Takes the negotiation off the table and hands back what it holds, unless it has ended or was replaced meanwhile.
     * The session's lock comes before the manager's, the order {@link #settle} uses: a running settlement finishes
     * first, and the two can never wait for each other.
     */
    private boolean end(User user, Negotiation negotiation) {
        if (user == null || negotiation == null) return false;

        int userId = user.getUserInfo().getId();
        synchronized (negotiation.session()) {
            synchronized (this) {
                if (this.sessions.get(userId) != negotiation) return false;
                this.sessions.remove(userId);
            }
            returnHeldItems(user, negotiation.session());
        }
        return true;
    }

    private void returnHeldItems(User user, WiredTradingSession session) {
        List<Integer> returned = session.close();
        if (returned.isEmpty() || user == null || user.getClient() == null) return;

        user.getClient().sendResponse(new InventoryRefreshComposer());
    }

    /**
     * The real inventory behind a session. Takes an item out while it sits on the table and puts it
     * back on the way out, which is exactly what a room trade does — offering something must not
     * leave it sellable somewhere else at the same time.
     */
    private static final class InventoryVault implements WiredTradingSession.ItemVault {
        private final User user;

        /**
         * Taking an item removes it from the inventory, so the inventory can no longer answer for it.
         * The vault keeps the reference: without it, handing an item back after a cancellation would
         * silently do nothing and the player would simply have lost it.
         */
        private final Map<Integer, UserItem> held = new LinkedHashMap<>();

        private InventoryVault(User user) {
            this.user = user;
        }

        @Override
        public synchronized boolean take(int itemId) {
            if (this.held.containsKey(itemId)) return false;

            UserItem item = this.user.getInventory().getItemsComponent().getUserItem(itemId);
            if (item == null || !InteractionWiredChest.canStore(item)) return false;
            if (!this.user.getInventory().getItemsComponent().takeUserItemsAtomically(List.of(item))) return false;

            this.held.put(itemId, item);
            return true;
        }

        @Override
        public synchronized void giveBack(int itemId) {
            UserItem item = this.held.remove(itemId);
            if (item != null) this.user.getInventory().getItemsComponent().addItem(item);
        }

        @Override
        public synchronized OfferedItem describe(int itemId) {
            UserItem item = this.held.get(itemId);
            if (item == null)
                item = this.user.getInventory().getItemsComponent().getUserItem(itemId);
            if (item == null || item.getBaseItem() == null) return null;

            boolean wall = item.getBaseItem().getType() == FurnitureType.WALL;
            String poster = wall && "poster".equals(item.getBaseItem().getName()) ? item.getExtradata() : "";
            return new OfferedItem(itemId, wall, item.getBaseItem().getId(), poster, ChestAirWire.creditValue(item));
        }

        /** Look at a held item without taking it out of the vault's hands. */
        synchronized UserItem peek(int itemId) {
            return this.held.get(itemId);
        }

        /** Every item on the table, in the order it was put down. */
        synchronized List<UserItem> heldItems() {
            return new ArrayList<>(this.held.values());
        }

        /** What the credit furni on the table are worth together. */
        synchronized int heldCredits() {
            long sum = 0;
            for (UserItem item : this.held.values()) sum += ChestAirWire.creditValue(item);
            return (int) Math.min(sum, Integer.MAX_VALUE);
        }

        /** The item leaves the table for good (it went into a chest). */
        synchronized UserItem release(int itemId) {
            return this.held.remove(itemId);
        }
    }
}
