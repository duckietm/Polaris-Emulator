package polaris.hotel.items.interactions.wired.chest;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import polaris.WiredCompatibilityDiagnostics;
import polaris.hotel.wired.core.WiredManager;

/**
 * State of a player-facing wired chest (Scrigno). Holds the stored CONTENTS (a list of {@link Entry}
 * rows — currency {@link #KIND_CURRENCY} or furni base-types {@link #KIND_FURNI}) PLUS the chest's
 * player-facing CONFIG (name / description / access flags / capacity / appearance / notification prefs).
 * Persisted as JSON in the chest furni's own {@code items.wired_data}, serialized via
 * {@link WiredManager#getGson()}. Old payloads ({@code {entries:[...]}}) still load — the config fields
 * just default.
 *
 * <p>Pure model — no room/DB access — so it stays unit-testable.</p>
 *
 * <p><b>Thread-safety:</b> a chest's contents are mutated from several threads — the per-channel
 * Netty handler for player packets (deposit/withdraw), other players' channels, and the room/wired
 * thread (wired chest effects and contract transactions). Every method that reads or mutates the
 * entries / stored furni / log therefore synchronizes on this instance, and the collection getters
 * return defensive snapshots so callers can iterate without racing a concurrent mutation. The
 * combined {@code depositCurrency} / {@code withdrawCurrency} / {@code tryDepositFurni} /
 * {@code removeFurniByWireType} operations are the atomic building blocks the packet handlers use so
 * a check-then-act can't be split by another thread (which is how items/currency would otherwise be
 * duplicated).</p>
 */
public class ChestStorage {
    public static final int KIND_CURRENCY = 0;
    public static final int KIND_FURNI = 1;

    public static final int DEFAULT_CAPACITY = 5000;
    public static final int CAPACITY_STEP = 5000;
    public static final int MAX_CAPACITY = 1_000_000;

    /** What a starter chest holds. Deliberately below {@link #DEFAULT_CAPACITY}: it is a taste. */
    public static final int STARTER_CAPACITY = 500;

    /** How many stored items a chest can show on top of itself. The sprite has room for four. */
    public static final int MAX_PREVIEW_ITEMS = 4;

    /** A single chest row. {@code type} is the currency type (KIND_CURRENCY) or base item id (KIND_FURNI). */
    public static class Entry {
        public int kind;
        public int type;
        public int quantity;

        public Entry() {}

        public Entry(int kind, int type, int quantity) {
            this.kind = kind;
            this.type = type;
            this.quantity = quantity;
        }
    }

    public static final int MAX_LOG = 50;

    /** A transaction-log row (deposit / withdraw), newest first. */
    public static class LogEntry {
        public String type; // "deposit" | "withdraw"
        public long timestamp; // epoch millis
        public String userName;
        public int withdrawn;
        public int deposited;

        public LogEntry() {}

        public LogEntry(String type, long timestamp, String userName, int withdrawn, int deposited) {
            this.type = type;
            this.timestamp = timestamp;
            this.userName = userName;
            this.withdrawn = withdrawn;
            this.deposited = deposited;
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    private final List<LogEntry> log = new ArrayList<>();
    private final List<ChestFurniStoredItem> furniItems = new ArrayList<>();
    private int nextFurniInventoryId = 1;

    /** What orders the random previews: hidden, and the same until the chest is loaded again. */
    private final long previewSeed = ThreadLocalRandom.current().nextLong();

    /** The order wired hands items out at random while the preview announces them ({@link ChestPreview#NEXT_GIVEN}). */
    private final long giveSeed = ThreadLocalRandom.current().nextLong();

    // --- player-facing config ---
    private String name = "";
    private String description = "";
    private boolean accessOpen = true; // everyone can open
    private boolean accessDonate = false; // everyone can donate
    private int capacityMax = DEFAULT_CAPACITY;
    private int appearanceState = 0; // 0 = open when someone looks inside
    private boolean notifyFull = false;
    private boolean notifyDonation = false;
    private boolean notifyWithdraw = false;
    private boolean notifyEmpty = false;
    private boolean notifyWired = false;
    private int notifyMode = 0; // 0 = always
    /**
     * Anti-theft switch, set from the chest's own window or across the room from the wired chests
     * tab. A locked chest refuses everything anyone <em>else</em> does by hand, deposits included,
     * and wired cannot take from it either. The owner is never locked out of their own chest, which
     * is what makes the lock safe to leave on.
     */
    private boolean locked = false;

    /**
     * Closes the chest by itself when its owner leaves the room, so a chest is never left open behind
     * someone who has walked away.
     */
    private boolean autoLock = false;

    /**
     * Whether wired may reach this chest at all.
     *
     * <p>A one-way upgrade: a chest starts as storage and its owner decides to make it part of the
     * room's machinery. It cannot be turned back off, because a room built around a chest would break
     * the moment somebody did.
     */
    private boolean wiredEnabled = false;

    /**
     * Whether the chest shows some of what it holds on top of itself, and how many.
     *
     * <p>Off by default on purpose: a preview tells the whole room what is in your chest, which is
     * something to opt into rather than to discover.
     */
    private int previewMode = 0;

    private int previewAmount = 1;

    /**
     * A ceiling the owner sets by hand, at or below the capacity they have actually bought. Buying
     * more room and choosing to use it are two different decisions: a chest can be big and still be
     * told to stop at five hundred.
     */
    private int capacity = DEFAULT_CAPACITY;

    /**
     * The stored form of a capacity set to 0 ({@code wiredchests.capacity_info.rule_4}): every contract payment goes on
     * to the owner. A stored 0 is a chest from before the setting existed and means everything it bought.
     */
    private static final int KEEPS_NOTHING = -1;

    /** How many capacity upgrades were bought (AIR {@code capacity_level}). */
    private int capacityLevel = 0;

    /** Coins the official coin chest holds: credits, stored as the credits currency entry. */
    public static final int COINS_TYPE = -1;

    /**
     * Apply the AIR capacity rules for this chest's kind: the bought ceiling follows the capacity
     * level, and an owner ceiling above it comes down to it. A ceiling of zero means "use it all".
     */
    public synchronized void configureCapacity(int kind, boolean starter) {
        this.capacityLevel = Math.max(0, Math.min(this.capacityLevel, ChestCapacity.maxLevel(kind, starter)));
        boolean wasUsingEverything = this.capacity == 0 || this.capacity >= this.capacityMax;
        this.capacityMax = ChestCapacity.maxCapacity(kind, starter, this.capacityLevel);
        if (wasUsingEverything || this.capacity > this.capacityMax) this.capacity = this.capacityMax;
    }

    public synchronized int getCapacityLevel() {
        return this.capacityLevel;
    }

    /**
     * Buy {@code levels} more capacity levels.
     *
     * @return false when that would pass the kind's top level; nothing changes then
     */
    public synchronized boolean upgradeCapacity(int levels, int kind, boolean starter) {
        if (levels <= 0 || levels > ChestCapacity.maxLevel(kind, starter) - this.capacityLevel) return false;

        boolean wasUsingEverything = this.capacity == 0 || this.capacity >= this.capacityMax;
        this.capacityLevel += levels;
        this.capacityMax = ChestCapacity.maxCapacity(kind, starter, this.capacityLevel);
        if (wasUsingEverything) this.capacity = this.capacityMax;
        return true;
    }

    /** The coins in a coin chest. */
    public synchronized int getCoins() {
        return this.count(KIND_CURRENCY, COINS_TYPE);
    }

    /** Put stored furni rows back after a move the database refused. Ids are kept. */
    public synchronized void restoreFurniItems(List<ChestFurniStoredItem> rows) {
        if (rows == null) return;
        for (ChestFurniStoredItem row : rows) {
            if (row != null && !this.furniItems.contains(row)) this.addFurniItem(row);
        }
        this.furniItems.sort(java.util.Comparator.comparingLong((ChestFurniStoredItem row) -> row.transactionId)
                .thenComparingInt(row -> row.inventoryId));
    }

    /** Defensive snapshot — safe to iterate off-thread; mutate the chest through the dedicated methods. */
    public synchronized List<Entry> entries() {
        return new ArrayList<>(this.entries);
    }

    /** Defensive snapshot (element references preserved, so field reads on the rows are still live). */
    public synchronized List<ChestFurniStoredItem> furniItems() {
        return new ArrayList<>(this.furniItems);
    }

    /** The stored furni the preview shows, as its mode orders them. */
    synchronized List<ChestFurniStoredItem> previewedFurni() {
        return ChestPreview.pick(
                this.furniItems, this.previewMode, this.getPreviewAmount(), this.previewSeed, this.giveSeed);
    }

    public synchronized int furniItemCount() {
        return this.furniItems.size();
    }

    /** Add one stored furni row (v2). Keeps aggregate {@link #KIND_FURNI} entries in sync for wired conditions. */
    public synchronized ChestFurniStoredItem addFurniItem(ChestFurniStoredItem item) {
        this.assignInventoryId(item);
        this.furniItems.add(item);
        this.add(KIND_FURNI, item.baseItemId, 1);
        return item;
    }

    /**
     * Capacity-guarded furni add. Returns false (and adds nothing) when the chest is already at
     * capacity, so a concurrent deposit can't push it over the limit. Atomic.
     */
    public synchronized boolean tryDepositFurni(ChestFurniStoredItem item) {
        if (item == null || this.furniItems.size() >= this.getCapacity()) {
            return false;
        }
        this.addFurniItem(item);
        return true;
    }

    /** Remove every stored furni row and clear aggregate {@link #KIND_FURNI} entries. */
    public synchronized List<ChestFurniStoredItem> removeAllFurniItems() {
        if (this.furniItems.isEmpty()) {
            return List.of();
        }
        List<ChestFurniStoredItem> removed = new ArrayList<>(this.furniItems);
        this.furniItems.clear();
        this.entries.removeIf(e -> e.kind == KIND_FURNI);
        return removed;
    }

    /** Remove up to {@code amount} rows matching a {@link ChestItemType} wire identity. */
    public synchronized List<ChestFurniStoredItem> removeFurniByType(
            boolean wallItem, int baseItemId, String legacyPosterId, int amount) {
        List<ChestFurniStoredItem> removed = new ArrayList<>();
        if (amount <= 0) return removed;

        String poster = legacyPosterId == null ? "" : legacyPosterId;
        var it = this.furniItems.iterator();
        while (it.hasNext() && removed.size() < amount) {
            ChestFurniStoredItem item = it.next();
            if (item.wallItem != wallItem || item.baseItemId != baseItemId) continue;
            String itemPoster = item.legacyPosterId == null ? "" : item.legacyPosterId;
            if (wallItem && !poster.equals(itemPoster)) continue;
            removed.add(item);
            it.remove();
            this.take(KIND_FURNI, baseItemId, 1);
        }
        return removed;
    }

    /**
     * Removes up to {@code amount} stored furni rows in the official chest iteration order: 0 random,
     * 1 oldest first, 2 newest first. A chest that shows which items go next at random hands out those.
     * Keeps the aggregate {@link #KIND_FURNI} entries in sync. Atomic.
     */
    public synchronized List<ChestFurniStoredItem> removeFurniInOrder(
            int iterationType, int amount, java.util.Random random) {
        List<ChestFurniStoredItem> removed = new ArrayList<>();
        if (amount <= 0 || this.furniItems.isEmpty()) return removed;

        List<ChestFurniStoredItem> order = new ArrayList<>(this.furniItems);
        if (iterationType == 2) {
            java.util.Collections.reverse(order);
        } else if (iterationType != 1 && this.previewMode == ChestPreview.NEXT_GIVEN) {
            ChestPreview.sortRandomly(order, this.giveSeed);
        } else if (iterationType != 1) {
            java.util.Collections.shuffle(order, random);
        }
        for (ChestFurniStoredItem item : order) {
            if (removed.size() >= amount) break;
            if (this.furniItems.remove(item)) {
                removed.add(item);
                this.take(KIND_FURNI, item.baseItemId, 1);
            }
        }
        return removed;
    }

    /** Remove the stored rows with these inventory ids, keeping the aggregate entries in sync. Atomic. */
    synchronized List<ChestFurniStoredItem> removeFurniByInventoryIds(java.util.Collection<Integer> inventoryIds) {
        List<ChestFurniStoredItem> removed = new ArrayList<>();
        if (inventoryIds == null || inventoryIds.isEmpty()) return removed;

        var it = this.furniItems.iterator();
        while (it.hasNext()) {
            ChestFurniStoredItem item = it.next();
            if (!inventoryIds.contains(item.inventoryId)) continue;
            removed.add(item);
            it.remove();
            this.take(KIND_FURNI, item.baseItemId, 1);
        }
        return removed;
    }

    /** Floor-item shortcut for legacy withdraw wire [baseItemId, amount]. */
    public synchronized List<ChestFurniStoredItem> removeFurniByBaseItemId(int baseItemId, int amount) {
        return removeFurniByType(false, baseItemId, "", amount);
    }

    /**
     * Quantity of stored rows matching a CLIENT-facing type id ({@link ChestFurniStoredItem#wireTypeId()}
     * — the sprite id the client saw and echoes back on withdraw, not the internal base item id).
     */
    public synchronized int countFurniByWireType(boolean wallItem, int wireTypeId, String legacyPosterId) {
        String poster = legacyPosterId == null ? "" : legacyPosterId;
        int count = 0;
        for (ChestFurniStoredItem item : this.furniItems) {
            if (item.wallItem != wallItem || item.wireTypeId() != wireTypeId) continue;
            String itemPoster = item.legacyPosterId == null ? "" : item.legacyPosterId;
            if (wallItem && !poster.equals(itemPoster)) continue;
            count++;
        }
        return count;
    }

    /** Like {@link #removeFurniByType} but matching the CLIENT-facing type id (sprite id) instead. Atomic. */
    public synchronized List<ChestFurniStoredItem> removeFurniByWireType(
            boolean wallItem, int wireTypeId, String legacyPosterId, int amount) {
        List<ChestFurniStoredItem> removed = new ArrayList<>();
        if (amount <= 0) return removed;

        String poster = legacyPosterId == null ? "" : legacyPosterId;
        var it = this.furniItems.iterator();
        while (it.hasNext() && removed.size() < amount) {
            ChestFurniStoredItem item = it.next();
            if (item.wallItem != wallItem || item.wireTypeId() != wireTypeId) continue;
            String itemPoster = item.legacyPosterId == null ? "" : item.legacyPosterId;
            if (wallItem && !poster.equals(itemPoster)) continue;
            removed.add(item);
            it.remove();
            this.take(KIND_FURNI, item.baseItemId, 1);
        }
        return removed;
    }

    /** Expand legacy aggregate furni rows into per-item storage (called once on load). */
    public synchronized void migrateAggregatedFurniToItems() {
        if (!this.furniItems.isEmpty()) return;

        for (Entry e : this.entries) {
            if (e.kind != KIND_FURNI || e.quantity <= 0) continue;
            for (int i = 0; i < e.quantity; i++) {
                ChestFurniStoredItem item = new ChestFurniStoredItem();
                item.baseItemId = e.type;
                item.stuffDataFormat = ChestFurniWireUtil.LEGACY_FORMAT;
                item.extradata = "0";
                item.extra = 0;
                this.assignInventoryId(item);
                this.furniItems.add(item);
            }
        }
    }

    private void assignInventoryId(ChestFurniStoredItem item) {
        if (item.inventoryId <= 0) {
            item.inventoryId = this.nextFurniInventoryId++;
        } else if (item.inventoryId >= this.nextFurniInventoryId) {
            this.nextFurniInventoryId = item.inventoryId + 1;
        }
    }

    public synchronized boolean isEmpty() {
        return this.entries.isEmpty();
    }

    /** Total quantity across every entry of a kind. */
    public synchronized int total(int kind) {
        int sum = 0;
        for (Entry e : this.entries) {
            if (e.kind == kind) {
                sum += Math.max(0, e.quantity);
            }
        }
        return sum;
    }

    /** Quantity held for a specific kind+type. */
    public synchronized int count(int kind, int type) {
        int sum = 0;
        for (Entry e : this.entries) {
            if (e.kind == kind && e.type == type) {
                sum += Math.max(0, e.quantity);
            }
        }
        return sum;
    }

    public synchronized boolean has(int kind, int type, int quantity) {
        return this.count(kind, type) >= quantity;
    }

    /** Distinct types present for a kind, in insertion order. */
    public synchronized List<Integer> distinctTypes(int kind) {
        Set<Integer> seen = new LinkedHashSet<>();
        for (Entry e : this.entries) {
            if (e.kind == kind && e.quantity > 0) {
                seen.add(e.type);
            }
        }
        return new ArrayList<>(seen);
    }

    /**
     * Capacity-guarded currency deposit. Accepts at most what fits under {@link #getCapacity()},
     * adds it, and returns the accepted amount (0 when full) so the caller debits the user by exactly
     * that. Atomic, so two concurrent deposits can't jointly overflow the capacity.
     */
    public synchronized int depositCurrency(int currencyType, int amount) {
        if (amount <= 0) {
            return 0;
        }
        int capacityLeft = this.getCapacity() - this.total(KIND_CURRENCY);
        int accepted = Math.min(amount, capacityLeft);
        if (accepted <= 0) {
            return 0;
        }
        this.add(KIND_CURRENCY, currencyType, accepted);
        return accepted;
    }

    /**
     * Currency withdraw. {@code amount < 0} withdraws all of that type. Returns how much was actually
     * removed (never more than is present, never negative) so the caller credits the user by exactly
     * that. Atomic.
     */
    public synchronized int withdrawCurrency(int currencyType, int amount) {
        int available = this.count(KIND_CURRENCY, currencyType);
        if (available <= 0) {
            return 0;
        }
        int requested = (amount < 0) ? available : Math.min(amount, available);
        if (requested <= 0) {
            return 0;
        }
        return this.take(KIND_CURRENCY, currencyType, requested);
    }

    /** Add quantity to a kind+type, merging into the existing entry if present. No-op for quantity &lt;= 0. */
    public synchronized void add(int kind, int type, int quantity) {
        if (quantity <= 0) {
            return;
        }
        for (Entry e : this.entries) {
            if (e.kind == kind && e.type == type) {
                e.quantity += quantity;
                return;
            }
        }
        this.entries.add(new Entry(kind, type, quantity));
    }

    /**
     * Remove up to {@code quantity} of a specific kind+type. Returns how many were actually removed
     * (capped by what's available). Entries that reach zero are dropped. Never goes negative.
     */
    public synchronized int take(int kind, int type, int quantity) {
        if (quantity <= 0) {
            return 0;
        }
        int taken = 0;
        var it = this.entries.iterator();
        while (it.hasNext() && taken < quantity) {
            Entry e = it.next();
            if (e.kind != kind || e.type != type || e.quantity <= 0) {
                continue;
            }
            int remove = Math.min(e.quantity, quantity - taken);
            e.quantity -= remove;
            taken += remove;
            if (e.quantity <= 0) {
                it.remove();
            }
        }
        return taken;
    }

    // --- config getters/setters ---
    public String getName() {
        return this.name == null ? "" : this.name;
    }

    public void setName(String value) {
        this.name = (value == null) ? "" : value;
    }

    public String getDescription() {
        return this.description == null ? "" : this.description;
    }

    public void setDescription(String value) {
        this.description = (value == null) ? "" : value;
    }

    public boolean isAccessOpen() {
        return this.accessOpen;
    }

    public void setAccessOpen(boolean value) {
        this.accessOpen = value;
    }

    public boolean isAccessDonate() {
        return this.accessDonate;
    }

    public void setAccessDonate(boolean value) {
        this.accessDonate = value;
    }

    public int getCapacityMax() {
        return this.capacityMax <= 0 ? DEFAULT_CAPACITY : this.capacityMax;
    }

    public void setCapacityMax(int value) {
        this.capacityMax = Math.max(DEFAULT_CAPACITY, Math.min(MAX_CAPACITY, value));
    }

    /**
     * Shrink a starter chest to its own ceiling.
     *
     * <p>Separate from {@link #setCapacityMax(int)} because that one floors at the ordinary default
     * -- which is the right guard for a chest somebody bought and the wrong one for a chest that is
     * meant to be small. Only applied while the chest is still at its default, so a starter that was
     * somehow grown keeps what it has rather than losing it.
     */
    public synchronized void applyStarterCeiling() {
        if (this.capacityMax != DEFAULT_CAPACITY) return;

        this.capacityMax = STARTER_CAPACITY;
        if (this.capacity > STARTER_CAPACITY || this.capacity <= 0) this.capacity = STARTER_CAPACITY;
    }

    public int getAppearanceState() {
        return this.appearanceState;
    }

    public void setAppearanceState(int value) {
        this.appearanceState = value;
    }

    public boolean isNotifyFull() {
        return this.notifyFull;
    }

    public boolean isNotifyDonation() {
        return this.notifyDonation;
    }

    public boolean isNotifyWithdraw() {
        return this.notifyWithdraw;
    }

    public boolean isNotifyEmpty() {
        return this.notifyEmpty;
    }

    public boolean isNotifyWired() {
        return this.notifyWired;
    }

    public int getNotifyMode() {
        return this.notifyMode;
    }

    public boolean isLocked() {
        return this.locked;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    public boolean isWiredEnabled() {
        return this.wiredEnabled;
    }

    /**
     * One way only: a room built on a chest must not lose it.
     *
     * <p>The upgrade leaves the chest locked, as the official hotel does: a freshly upgraded chest is
     * not open to wired (or anyone but its owner) until the owner unlocks it on purpose.
     */
    public void enableWired() {
        if (this.wiredEnabled) return;

        this.wiredEnabled = true;
        this.locked = true;
    }

    public int getPreviewMode() {
        return this.previewMode;
    }

    public int getPreviewAmount() {
        return Math.max(1, Math.min(this.previewAmount, MAX_PREVIEW_ITEMS));
    }

    public void setPreview(int mode, int amount) {
        // AIR preview modes 0 (off) to 7.
        this.previewMode = Math.max(0, Math.min(mode, 7));
        this.previewAmount = Math.max(1, Math.min(amount, MAX_PREVIEW_ITEMS));
    }

    public boolean isAutoLock() {
        return this.autoLock;
    }

    public void setAutoLock(boolean autoLock) {
        this.autoLock = autoLock;
    }

    /**
     * Close the chest because its owner has left the room.
     *
     * @return true when this call is what locked it, so the caller knows the state changed
     */
    public synchronized boolean applyAutoLockOnOwnerExit() {
        if (!this.autoLock || this.locked) return false;

        this.locked = true;
        return true;
    }

    /** The effective ceiling: what the owner asked for, never above what they own. */
    public synchronized int getCapacity() {
        if (this.capacity == KEEPS_NOTHING) return 0;
        return Math.min(this.capacity <= 0 ? this.capacityMax : this.capacity, this.capacityMax);
    }

    /** The owner's ceiling, at most what they bought; 0 keeps nothing in the chest. */
    public synchronized void setCapacity(int capacity) {
        this.capacity = capacity == 0 ? KEEPS_NOTHING : Math.max(1, Math.min(capacity, this.capacityMax));
    }

    /**
     * Buy more room.
     *
     * <p>A ceiling that was sitting at the old maximum was not a decision, it was the absence of one,
     * so it follows the purchase up -- paying to enlarge a chest has to enlarge it. A ceiling the
     * owner deliberately lowered stays where they put it, and the room they just bought waits for
     * them to use it.
     */
    public synchronized void growCapacity(int extra) {
        if (extra <= 0) return;

        boolean wasUsingEverything = this.capacity >= this.capacityMax || this.capacity == 0;
        this.setCapacityMax(this.capacityMax + extra);
        if (wasUsingEverything) this.capacity = this.capacityMax;
    }

    public void setNotifications(
            boolean full, boolean donation, boolean withdraw, boolean empty, boolean wired, int mode) {
        this.notifyFull = full;
        this.notifyDonation = donation;
        this.notifyWithdraw = withdraw;
        this.notifyEmpty = empty;
        this.notifyWired = wired;
        this.notifyMode = mode;
    }

    /** Defensive snapshot — safe to iterate off-thread. */
    public synchronized List<LogEntry> getLog() {
        return new ArrayList<>(this.log);
    }

    /** Record a transaction at the head of the log, keeping at most {@link #MAX_LOG} rows. */
    public synchronized void addLog(LogEntry entry) {
        if (entry == null) return;
        this.log.addFirst(entry);
        while (this.log.size() > MAX_LOG) {
            this.log.remove(this.log.size() - 1);
        }
    }

    public synchronized String toJson() {
        JsonData data = new JsonData(this.entries);
        data.name = this.name;
        data.description = this.description;
        data.accessOpen = this.accessOpen;
        data.accessDonate = this.accessDonate;
        data.capacityMax = this.capacityMax;
        data.appearanceState = this.appearanceState;
        data.notifyFull = this.notifyFull;
        data.notifyDonation = this.notifyDonation;
        data.notifyWithdraw = this.notifyWithdraw;
        data.notifyEmpty = this.notifyEmpty;
        data.notifyWired = this.notifyWired;
        data.notifyMode = this.notifyMode;
        data.locked = this.locked;
        data.autoLock = this.autoLock;
        data.wiredEnabled = this.wiredEnabled;
        data.previewMode = this.previewMode;
        data.previewAmount = this.previewAmount;
        data.capacity = this.capacity;
        data.log = this.log;
        data.furniItems = this.furniItems;
        data.nextFurniInventoryId = this.nextFurniInventoryId;
        return WiredManager.getGson().toJson(data);
    }

    /**
     * The chest's settings as {@code wired_chests.settings} stores them: everything the windows edit
     * plus the rolling log, but none of the contents -- coins and furni have their own storage.
     */
    public synchronized String toSettingsJson() {
        JsonData data = new JsonData();
        data.entries = null;
        data.name = this.name;
        data.description = this.description;
        data.accessOpen = this.accessOpen;
        data.accessDonate = this.accessDonate;
        data.capacityMax = this.capacityMax;
        data.appearanceState = this.appearanceState;
        data.notifyFull = this.notifyFull;
        data.notifyDonation = this.notifyDonation;
        data.notifyWithdraw = this.notifyWithdraw;
        data.notifyEmpty = this.notifyEmpty;
        data.notifyWired = this.notifyWired;
        data.notifyMode = this.notifyMode;
        data.locked = this.locked;
        data.autoLock = this.autoLock;
        data.wiredEnabled = this.wiredEnabled;
        data.previewMode = this.previewMode;
        data.previewAmount = this.previewAmount;
        data.capacity = this.capacity;
        data.log = this.log;
        return WiredManager.getGson().toJson(data);
    }

    /**
     * Build a chest from its stored state (AIR model).
     *
     * @param settings {@code wired_chests.settings}; a missing or broken value reads as defaults
     * @param coins the coins of a coin chest
     * @param capacityLevel the bought capacity level
     * @param furni the stored furni, oldest first
     */
    public static ChestStorage fromStore(
            String settings,
            int coins,
            int capacityLevel,
            List<ChestFurniStoredItem> furni,
            int kind,
            boolean starter) {
        ChestStorage chest = new ChestStorage();
        // A store row always carries the upgrade flag explicitly; absent means a fresh, unupgraded chest.
        chest.wiredEnabled = false;
        if (settings != null && settings.startsWith("{")) {
            try {
                JsonData data = WiredManager.getGson().fromJson(settings, JsonData.class);
                if (data != null) chest.readConfig(data, false);
            } catch (Exception malformed) {
                WiredCompatibilityDiagnostics.record(
                        WiredCompatibilityDiagnostics.FailurePoint.CHEST_STORAGE_NUMERIC_FIELD, malformed);
            }
        }
        if (coins > 0) chest.add(KIND_CURRENCY, COINS_TYPE, coins);
        if (furni != null) {
            for (ChestFurniStoredItem item : furni) {
                if (item != null) chest.addFurniItem(item);
            }
        }
        chest.capacityLevel = Math.max(0, capacityLevel);
        chest.configureCapacity(kind, starter);
        return chest;
    }

    private void readConfig(JsonData data, boolean legacyWiredDefault) {
        this.name = (data.name == null) ? "" : data.name;
        this.description = (data.description == null) ? "" : data.description;
        this.accessOpen = data.accessOpen;
        this.accessDonate = data.accessDonate;
        this.capacityMax = (data.capacityMax <= 0) ? DEFAULT_CAPACITY : data.capacityMax;
        this.appearanceState = data.appearanceState;
        this.notifyFull = data.notifyFull;
        this.notifyDonation = data.notifyDonation;
        this.notifyWithdraw = data.notifyWithdraw;
        this.notifyEmpty = data.notifyEmpty;
        this.notifyWired = data.notifyWired;
        this.notifyMode = data.notifyMode;
        this.locked = data.locked;
        this.autoLock = data.autoLock;
        this.wiredEnabled = (data.wiredEnabled == null) ? legacyWiredDefault : data.wiredEnabled;
        this.previewMode = data.previewMode;
        this.previewAmount = data.previewAmount <= 0 ? 1 : data.previewAmount;
        this.capacity = data.capacity > 0 || data.capacity == KEEPS_NOTHING ? data.capacity : this.capacityMax;
        if (data.log != null) {
            for (LogEntry le : data.log) {
                if (le != null) this.log.add(le);
            }
        }
    }

    /** Parse from a wired_data JSON string. Null / blank / malformed → an empty chest (never throws). */
    public static ChestStorage fromJson(String json) {
        ChestStorage chest = new ChestStorage();
        if (json == null || json.isEmpty() || !json.startsWith("{")) {
            return chest;
        }
        try {
            JsonData data = WiredManager.getGson().fromJson(json, JsonData.class);
            if (data != null) {
                if (data.entries != null) {
                    for (Entry e : data.entries) {
                        if (e != null && e.quantity > 0) {
                            chest.add(e.kind, e.type, e.quantity);
                        }
                    }
                }
                chest.name = (data.name == null) ? "" : data.name;
                chest.description = (data.description == null) ? "" : data.description;
                chest.accessOpen = data.accessOpen;
                chest.accessDonate = data.accessDonate;
                chest.capacityMax = (data.capacityMax <= 0) ? DEFAULT_CAPACITY : data.capacityMax;
                chest.appearanceState = data.appearanceState;
                chest.notifyFull = data.notifyFull;
                chest.notifyDonation = data.notifyDonation;
                chest.notifyWithdraw = data.notifyWithdraw;
                chest.notifyEmpty = data.notifyEmpty;
                chest.notifyWired = data.notifyWired;
                chest.notifyMode = data.notifyMode;
                chest.locked = data.locked;
                chest.autoLock = data.autoLock;
                // Absent means a chest saved before the upgrade existed, and every one of those
                // already answered wired. Reading it as "not upgraded" would silently break every
                // room built on one.
                chest.wiredEnabled = (data.wiredEnabled == null) || data.wiredEnabled;
                chest.previewMode = data.previewMode;
                chest.previewAmount = data.previewAmount <= 0 ? 1 : data.previewAmount;
                // Absent in a payload written before the owner could set one: fall back to the
                // bought capacity, which is what the chest behaved as.
                chest.capacity =
                        data.capacity > 0 || data.capacity == KEEPS_NOTHING ? data.capacity : chest.capacityMax;
                if (data.log != null) {
                    for (LogEntry le : data.log) {
                        if (le != null) chest.log.add(le);
                    }
                }
                if (data.furniItems != null) {
                    for (ChestFurniStoredItem fi : data.furniItems) {
                        if (fi != null) {
                            chest.assignInventoryId(fi);
                            chest.furniItems.add(fi);
                        }
                    }
                }
                if (data.nextFurniInventoryId > 0) {
                    chest.nextFurniInventoryId = data.nextFurniInventoryId;
                }
            }
            chest.migrateAggregatedFurniToItems();
        } catch (Exception ignored) {
            // malformed payload → empty chest
            WiredCompatibilityDiagnostics.record(
                    WiredCompatibilityDiagnostics.FailurePoint.CHEST_STORAGE_NUMERIC_FIELD, ignored);
        }
        return chest;
    }

    static class JsonData {
        List<Entry> entries;
        String name = "";
        String description = "";
        boolean accessOpen = true;
        boolean accessDonate = false;
        int capacityMax = DEFAULT_CAPACITY;
        int appearanceState = 0;
        boolean notifyFull = false;
        boolean notifyDonation = false;
        boolean notifyWithdraw = false;
        boolean notifyEmpty = false;
        boolean notifyWired = false;
        int notifyMode = 0;
        boolean locked = false;
        boolean autoLock = false;
        Boolean wiredEnabled;
        int previewMode = 0;
        int previewAmount = 1;
        int capacity = 0;
        List<LogEntry> log;
        List<ChestFurniStoredItem> furniItems;
        int nextFurniInventoryId = 1;

        JsonData() {}

        JsonData(List<Entry> entries) {
            this.entries = entries;
        }
    }
}
