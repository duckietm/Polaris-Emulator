package polaris.hotel.items.interactions.wired.chest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;
import polaris.hotel.items.interactions.wired.chest.ContractRequirementEvaluator.Match;
import polaris.hotel.items.interactions.wired.chest.ContractRequirementEvaluator.OfferedItem;
import polaris.hotel.items.interactions.wired.contract.InteractionWiredContract;

/**
 * One player's open negotiation with a wired contract.
 *
 * <p>A contract used to settle in a single instant: validate everything, apply everything, done. The
 * official client instead opens a trade-shaped window and walks five states — the player puts items
 * on the table, accepts, waits out a short countdown, then confirms. This is the server half of that
 * walk. It owns the state, the offered items and the clock; it decides nothing about packets, which
 * keeps the whole thing testable without a running hotel.
 *
 * <p>Two rules carry the safety. Items placed on the table are <strong>taken out of the inventory
 * while they sit there</strong>, exactly as a normal trade does, so the same chair cannot be offered
 * here and sold in the marketplace at once. And <strong>any change to the offer clears the
 * acceptance</strong> and drops back to {@link #STATE_ADDING_ITEMS}, so nothing can be slipped in
 * under a player who has already agreed.
 *
 * <p>A contract's table holds no more than the contract asks, as AIR's trade errors 4 ("you have already met the
 * requirements") and 5 ("exceeds the offering requirements") say: an item past the contract times its multiplier or
 * auto limit is refused ({@link #offerRefusal}), and the requirements are met only when the table is exactly one
 * alternative, that many times over ({@link ContractRequirementEvaluator#firstExact}). So what settles is what lies on
 * the table: a 30 coin price is never paid with a 50 credit furni. A chest deposit or a donation is an open table
 * ({@link #openTable()}): anything goes on it, up to the chest's room.
 */
public class WiredTradingSession {
    public static final int STATE_READY = 0;
    public static final int STATE_ADDING_ITEMS = 1;
    public static final int STATE_COUNTDOWN = 2;
    public static final int STATE_CONFIRMING = 3;
    public static final int STATE_CONFIRMED = 4;

    /** Same ceiling the room trade uses; the window has no more room than that either. */
    public static final int MAX_OFFERED_ITEMS = 1500;

    /**
     * Kinds of furni the table takes: AIR's offer grid has nine slots, one per kind with its count, and the
     * official error 2 ("too many different items") refuses a tenth.
     */
    static final int MAX_OFFERED_TYPES = 9;

    /**
     * The client counts three seconds between accepting and being allowed to confirm. The server does
     * not trust that clock, it only refuses a confirmation that arrives implausibly early.
     */
    public static final int CONFIRM_DELAY_MILLIS = 2_500;

    /** Reason ids on the cancellation. Zero is deliberate: the client stays silent for it. */
    public static final int FAILURE_SILENT = 0;

    public static final int FAILURE_TIMEOUT = 1;
    public static final int FAILURE_REQUIREMENTS = 2;
    public static final int FAILURE_LEFT_ROOM = 3;
    public static final int FAILURE_CONTRACT_GONE = 4;
    public static final int FAILURE_REWARD_UNAVAILABLE = 5;

    /** The confirmation came before the countdown ended; already the official reason. */
    static final int FAILURE_TOO_FAST = ChestTransactionFailures.TOO_FAST;

    /** {@link #offerRefusal}: the item may go on the table. */
    public static final int OFFER_ACCEPTED = -1;

    /** {@link #offerRefusal}: the table already meets every requirement (AIR trade error 4). */
    public static final int OFFER_ALREADY_MET = 4;

    /** {@link #offerRefusal}: the item would put more on the table than the contract asks (AIR trade error 5). */
    public static final int OFFER_EXCEEDS = 5;

    /**
     * The inventory seen from the session's side. Narrow on purpose: the state machine has no reason
     * to know what a {@code UserItem} is, and a fake makes every transition testable.
     */
    public interface ItemVault {
        /** Remove the item from the player's inventory and hold it. False when it is not available. */
        boolean take(int itemId);

        /** Hand a held item back, on removal or on any cancellation. */
        void giveBack(int itemId);

        /** What the item is, for matching against the contract. Null when it cannot be resolved. */
        OfferedItem describe(int itemId);
    }

    private final ContractRules rules;
    private final ContractMultiplier multiplier;
    private final ItemVault vault;
    private final IntUnaryOperator walletBalance;
    private final int timeoutSeconds;
    private final long openedAtMillis;

    /** Insertion-ordered so the window lists items the way the player added them. */
    private final Map<Integer, OfferedItem> offered = new LinkedHashMap<>();

    private int state = STATE_READY;
    private long acceptedAtMillis = 0L;
    private boolean closed = false;
    private int settledTimes = 0;
    private boolean openTable = false;

    public WiredTradingSession(
            ContractRules rules,
            ItemVault vault,
            IntUnaryOperator walletBalance,
            int timeoutSeconds,
            long openedAtMillis) {
        this(rules, ContractMultiplier.NONE, vault, walletBalance, Math.max(1, timeoutSeconds), openedAtMillis);
    }

    /**
     * @param multiplier how many times the contract runs; {@code rules} is the contract once
     * @param timeoutSeconds how long the offer stays open; zero or less never lapses (AIR: no
     *     countdown when the window gets no timeout)
     */
    public WiredTradingSession(
            ContractRules rules,
            ContractMultiplier multiplier,
            ItemVault vault,
            IntUnaryOperator walletBalance,
            int timeoutSeconds,
            long openedAtMillis) {
        this.rules = rules;
        this.multiplier = multiplier == null ? ContractMultiplier.NONE : multiplier;
        this.vault = vault;
        this.walletBalance = walletBalance;
        this.timeoutSeconds = Math.max(0, timeoutSeconds);
        this.openedAtMillis = openedAtMillis;
        this.state = STATE_ADDING_ITEMS;
    }

    /**
     * Make this an open table (a chest deposit, a donation): anything may be offered and an offer covering the rules is
     * enough, as before. Call it before anything is offered.
     */
    public WiredTradingSession openTable() {
        this.openTable = true;
        return this;
    }

    public boolean isOpenTable() {
        return this.openTable;
    }

    public int getState() {
        return this.state;
    }

    public boolean isClosed() {
        return this.closed;
    }

    /** The contract once, as the window shows it. */
    public ContractRules getRules() {
        return this.rules;
    }

    public ContractMultiplier getMultiplier() {
        return this.multiplier;
    }

    /** When the negotiation opened, in epoch milliseconds. */
    public long openedAtMillis() {
        return this.openedAtMillis;
    }

    /** True when the offer lapses at all. */
    public boolean hasTimeout() {
        return this.timeoutSeconds > 0;
    }

    /**
     * The window's "met" count, up to the multiplier's limit. With the auto multiplier it is how many runs the table is
     * exactly (zero while it is between two), since that is what confirming settles; otherwise how many whole runs it
     * covers, the fixed multiplier's "met k/N".
     */
    public int timesMet() {
        if (!this.openTable && this.multiplier.mode() == ContractMultiplier.MODE_AUTO) return exactRuns();
        return coveredRuns();
    }

    /** The runs, 1 up to the limit, the table is exactly; zero when it is none of them. */
    private int exactRuns() {
        List<OfferedItem> items = getOfferedItems();
        int credits = credits();
        for (int times = 1; times <= this.multiplier.limit(); times++) {
            if (ContractRequirementEvaluator.firstExact(this.rules.times(times), credits, items)
                    .satisfied()) return times;
        }
        return 0;
    }

    /** How many whole runs the table covers, up to the limit. */
    private int coveredRuns() {
        int limit = this.multiplier.limit();
        if (!matches(1)) return 0;

        // Paying k times implies paying k - 1 times, so the count can be searched for.
        int low = 1;
        int high = limit;
        while (low < high) {
            int middle = (low + high + 1) >>> 1;
            if (matches(middle)) low = middle;
            else high = middle - 1;
        }
        return low;
    }

    /** How many times the contract runs when the player confirms now: fixed, or what the offer covers. */
    public int timesToSettle() {
        return switch (this.multiplier.mode()) {
            case ContractMultiplier.MODE_FIXED -> this.multiplier.value();
            case ContractMultiplier.MODE_AUTO -> Math.max(1, timesMet());
            default -> 1;
        };
    }

    /** The contract scaled to {@link #timesToSettle()}: what the player pays and gets right now. */
    public ContractRules effectiveRules() {
        return this.rules.times(timesToSettle());
    }

    /** How many times the confirmed settlement runs the contract; zero before a confirmation. */
    public int settledTimes() {
        return this.settledTimes;
    }

    private boolean matches(int times) {
        return ContractRequirementEvaluator.firstSatisfied(
                        this.rules.times(times), this.walletBalance, getOfferedItems())
                .satisfied();
    }

    /** The items on the table, in the order the player put them there. */
    public List<OfferedItem> getOfferedItems() {
        return List.copyOf(this.offered.values());
    }

    /**
     * Seconds before the offer lapses. Never negative; zero means it has lapsed, int max that it never
     * does.
     */
    public int secondsLeft(long nowMillis) {
        if (!hasTimeout()) return Integer.MAX_VALUE;
        long elapsed = (nowMillis - this.openedAtMillis) / 1000L;
        return (int) Math.max(0L, this.timeoutSeconds - elapsed);
    }

    public boolean hasExpired(long nowMillis) {
        return secondsLeft(nowMillis) <= 0;
    }

    /**
     * Which alternative the current offer pays for, and what is still short, against the contract
     * scaled to {@link #timesToSettle()}; a match's rule index is the same in the unscaled rules.
     */
    public Match evaluate() {
        return matchAt(timesToSettle());
    }

    /** The offer against the contract {@code times} over: exactly for a contract, covering for an open table. */
    private Match matchAt(int times) {
        ContractRules scaled = this.rules.times(times);
        if (this.openTable) {
            return ContractRequirementEvaluator.firstSatisfied(scaled, this.walletBalance, getOfferedItems());
        }
        return ContractRequirementEvaluator.firstExact(scaled, credits(), getOfferedItems());
    }

    /** The coins on the table: the credit furni, as the wallet lookup values them. */
    private int credits() {
        return this.walletBalance == null
                ? 0
                : Math.max(0, this.walletBalance.applyAsInt(InteractionWiredContract.CURRENCY_CREDITS));
    }

    /**
     * Whether {@code next} may go on the table after {@code pending} (items accepted in the same batch but not taken
     * yet): {@link #OFFER_ACCEPTED}, {@link #OFFER_ALREADY_MET} when the table already is the contract at its limit,
     * or {@link #OFFER_EXCEEDS} when it would hold more than any alternative asks at the limit (furni of a type it does
     * not ask for, more of a type, more coins). An open table accepts anything.
     */
    public synchronized int offerRefusal(List<OfferedItem> pending, OfferedItem next) {
        if (this.openTable || next == null) return OFFER_ACCEPTED;

        List<OfferedItem> current = new ArrayList<>(this.offered.values());
        int credits = credits();
        if (pending != null) {
            for (OfferedItem item : pending) {
                if (item == null) continue;
                current.add(item);
                credits += item.creditValue();
            }
        }

        ContractRules most = this.rules.times(this.multiplier.limit());
        if (ContractRequirementEvaluator.firstExact(most, credits, current).satisfied()) return OFFER_ALREADY_MET;

        current.add(next);
        return ContractRequirementEvaluator.fitsAny(most, credits + next.creditValue(), current)
                ? OFFER_ACCEPTED
                : OFFER_EXCEEDS;
    }

    /** True when the player may press accept: the offer covers one of the alternatives. */
    public boolean canAccept() {
        return !this.closed && evaluate().satisfied();
    }

    /**
     * Put items on the table. Only meaningful while adding; anything already offered, unresolvable or
     * beyond the ceiling is skipped rather than failing the whole batch.
     *
     * @return how many were actually taken
     */
    public synchronized int offerItems(List<Integer> itemIds) {
        if (this.closed || this.state != STATE_ADDING_ITEMS || itemIds == null) return 0;

        int taken = 0;
        for (Integer itemId : itemIds) {
            if (itemId == null || this.offered.containsKey(itemId)) continue;
            if (this.offered.size() >= MAX_OFFERED_ITEMS) break;

            OfferedItem described = this.vault.describe(itemId);
            if (described == null) continue;
            if (offerRefusal(List.of(), described) != OFFER_ACCEPTED) continue;
            if (!this.vault.take(itemId)) continue;

            this.offered.put(itemId, described);
            taken++;
        }

        if (taken > 0) clearAcceptance();
        return taken;
    }

    /** Take items back off the table and return them to the inventory. */
    public synchronized int withdrawItems(List<Integer> itemIds) {
        if (this.closed || itemIds == null) return 0;

        int returned = 0;
        for (Integer itemId : itemIds) {
            if (itemId == null || !this.offered.containsKey(itemId)) continue;

            this.offered.remove(itemId);
            this.vault.giveBack(itemId);
            returned++;
        }

        if (returned > 0) clearAcceptance();
        return returned;
    }

    /**
     * The first half of accepting: the player agrees, and the countdown starts. Refused unless the
     * offer actually covers a rule, so the countdown never runs on an offer that cannot settle.
     */
    public synchronized boolean accept(long nowMillis) {
        if (this.closed || this.state != STATE_ADDING_ITEMS || !canAccept()) return false;

        this.state = STATE_COUNTDOWN;
        this.acceptedAtMillis = nowMillis;
        return true;
    }

    /**
     * The countdown has run out and the player may now confirm. Driven by the client, so the delay is
     * checked rather than trusted.
     */
    public synchronized boolean readyToConfirm(long nowMillis) {
        if (this.closed || this.state != STATE_COUNTDOWN) return false;
        if (nowMillis - this.acceptedAtMillis < CONFIRM_DELAY_MILLIS) return false;

        this.state = STATE_CONFIRMING;
        return true;
    }

    /**
     * The second half: the player confirms. Answers with the alternative to settle, or a failure id
     * when the offer stopped covering anything between accepting and confirming.
     *
     * <p>Moving to {@link #STATE_CONFIRMED} here is what makes the settlement single-shot: a second
     * confirmation finds the wrong state and is refused, so nothing can be paid out twice.
     */
    public synchronized Confirmation confirm(long nowMillis) {
        if (this.closed) return Confirmation.refused(FAILURE_SILENT);
        if (this.state == STATE_COUNTDOWN && !readyToConfirm(nowMillis)) return Confirmation.refused(FAILURE_TOO_FAST);
        if (this.state != STATE_CONFIRMING) return Confirmation.refused(FAILURE_SILENT);
        if (hasExpired(nowMillis)) return Confirmation.refused(FAILURE_TIMEOUT);

        int times = timesToSettle();
        Match match = matchAt(times);
        if (!match.satisfied()) return Confirmation.refused(FAILURE_REQUIREMENTS);

        this.settledTimes = times;
        this.state = STATE_CONFIRMED;
        return Confirmation.settle(match);
    }

    /**
     * Close the session and hand every held item back. Safe to call twice; the second call returns
     * nothing, which is what keeps a timeout racing a cancellation from duplicating items.
     */
    public synchronized List<Integer> close() {
        if (this.closed) return List.of();

        this.closed = true;
        this.state = STATE_READY;

        List<Integer> returned = new ArrayList<>(this.offered.keySet());
        for (Integer itemId : returned) this.vault.giveBack(itemId);
        this.offered.clear();
        return returned;
    }

    /**
     * Consume the items a settled rule claimed. They are already out of the inventory; this only
     * stops {@link #close()} handing them back afterwards.
     */
    public synchronized void consume(List<Integer> itemIds) {
        if (itemIds == null) return;
        for (Integer itemId : itemIds) this.offered.remove(itemId);
    }

    /** Back to adding items: the offer still stands, but the player has not agreed to it. */
    synchronized void withdrawAcceptance() {
        clearAcceptance();
    }

    private void clearAcceptance() {
        this.acceptedAtMillis = 0L;
        if (this.state == STATE_COUNTDOWN || this.state == STATE_CONFIRMING) {
            this.state = STATE_ADDING_ITEMS;
        }
    }

    /** The answer to a confirmation: settle this alternative, or fail for this reason. */
    public record Confirmation(boolean settled, Match match, int failureId) {
        static Confirmation settle(Match match) {
            return new Confirmation(true, match, FAILURE_SILENT);
        }

        static Confirmation refused(int failureId) {
            return new Confirmation(false, null, failureId);
        }
    }
}
