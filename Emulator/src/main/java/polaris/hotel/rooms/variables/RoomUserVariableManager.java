package polaris.hotel.rooms.variables;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.database.ReadRetry;
import polaris.hotel.items.interactions.InteractionWiredExtra;
import polaris.hotel.items.interactions.wired.extra.WiredExtraPointerVariable;
import polaris.hotel.items.interactions.wired.extra.WiredExtraUserVariable;
import polaris.hotel.items.interactions.wired.extra.WiredExtraVariableEcho;
import polaris.hotel.items.interactions.wired.extra.WiredExtraVariableReference;
import polaris.hotel.items.interactions.wired.extra.WiredVariableReferenceSupport;
import polaris.hotel.quests.WiredQuestVariables;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.WiredVariableDefinitionInfo;
import polaris.hotel.users.User;
import polaris.hotel.wired.core.WiredDailyTaskSupport;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wired.core.WiredPointerVariableSupport;
import polaris.hotel.wired.core.WiredSharedVariableChanges;
import polaris.hotel.wired.core.WiredVariableHolderLimit;
import polaris.hotel.wired.core.WiredVariableLevelSystemSupport;
import polaris.hotel.wired.core.WiredVariableTextConnectorSupport;
import polaris.hotel.wired.protocol.WiredVariableTargets;

public class RoomUserVariableManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(RoomUserVariableManager.class);

    private final Room room;
    private final RoomUserVariableRepository repository;
    private final IntSupplier currentTimestamp;
    private final ConcurrentHashMap<Integer, ConcurrentHashMap<Integer, RoomVariableAssignment>>
            activeAssignmentsByUserId;
    private final java.util.concurrent.atomic.AtomicBoolean broadcastRequested =
            new java.util.concurrent.atomic.AtomicBoolean(false);
    /** Holders whose stored values are loaded: from restore until they leave. */
    private final Set<Integer> residents = ConcurrentHashMap.newKeySet();
    /** Holders in the room whose stored values could not be read yet. */
    private final Map<Integer, ReadRetry> unread = new ConcurrentHashMap<>();
    /** Bumped whenever stored rows of a whole variable are deleted, so a load that raced it reads again. */
    private final AtomicLong storedClears = new AtomicLong();
    /** Bumped on every change to any holder's variables, live or saved; readers poll it to skip work. */
    private final AtomicLong changeVersion = new AtomicLong();

    private final RoomUserVariableStore store;
    /** The hotel's quest and daily task managers, behind the quest, quest chain and daily task variables. */
    private final Supplier<WiredQuestVariables.Managers> questManagers;

    public RoomUserVariableManager(Room room) {
        this(
                room,
                new RoomUserVariableRepository(() -> Emulator.getDatabase().getDataSource()),
                () -> Emulator.getIntUnixTimestamp());
    }

    RoomUserVariableManager(Room room, RoomUserVariableRepository repository, IntSupplier currentTimestamp) {
        this(room, repository, currentTimestamp, WiredQuestVariables.Managers::hotel);
    }

    RoomUserVariableManager(
            Room room,
            RoomUserVariableRepository repository,
            IntSupplier currentTimestamp,
            Supplier<WiredQuestVariables.Managers> questManagers) {
        this.questManagers = questManagers;
        this.room = room;
        this.repository = repository;
        this.currentTimestamp = currentTimestamp;
        this.activeAssignmentsByUserId = new ConcurrentHashMap<>();
        this.store = new RoomUserVariableStore(room, this, repository, currentTimestamp);
    }

    /** "user", "pet" or "bot", for the monitor line of a holder key. */
    private static String holderKindName(int holderKey) {
        UserVariableHolders.Kind kind = UserVariableHolders.kindOf(holderKey);
        return kind == null ? "user" : kind.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** The values of users in this room and the saved rows of users who are not. */
    public RoomUserVariableStore getStore() {
        return this.store;
    }

    public void restorePermanentAssignments(User user) {
        if (user == null || user.getUserInfo() == null) {
            return;
        }

        this.restorePermanentAssignments(user.getUserInfo().getId());
    }

    /**
     * Restores the permanent variables of the pets and bots in the room with one query; run once its
     * wired has loaded.
     */
    public void restoreUnitHolders() {
        Set<Integer> present = new LinkedHashSet<>();
        if (this.room.getCurrentPets() != null) {
            for (polaris.hotel.pets.Pet pet : this.room.getCurrentPets().values()) {
                if (pet != null) present.add(UserVariableHolders.ofPet(pet.getId()));
            }
        }
        if (this.room.getCurrentBots() != null) {
            for (polaris.hotel.bots.Bot bot : this.room.getCurrentBots().values()) {
                if (bot != null) present.add(UserVariableHolders.ofBot(bot.getId()));
            }
        }
        present.remove(0);
        if (present.isEmpty()) {
            return;
        }

        Map<Integer, List<RoomUserVariableRepository.StoredAssignment>> stored;
        try {
            stored = this.repository.findUnitHolders(this.room.getId());
        } catch (SQLException e) {
            LOGGER.error("Failed to restore pet and bot wired variables for room {}", this.room.getId(), e);
            present.forEach(this::noteUnread);
            return;
        }
        if (this.room.isFurniUnread()) {
            present.forEach(this::noteUnread);
            return;
        }

        for (Integer holder : present) {
            this.applyRestored(holder, stored.getOrDefault(holder, List.of()));
            this.unread.remove(holder);
            this.residents.add(holder);
        }
        this.broadcastSnapshot();
    }

    /** Restores the permanent variables of one holder (see {@link UserVariableHolders}). */
    public void restorePermanentAssignments(int userId) {
        if (!UserVariableHolders.isValid(userId)) {
            return;
        }

        if (userId > 0) {
            // Under the user's lock: a web API write of their saved rows lands before this read or waits.
            ReentrantLock lock = UserVariableLocks.of(this.room.getId(), userId);
            lock.lock();
            try {
                this.restoreStored(userId);
            } finally {
                lock.unlock();
            }
        } else {
            this.restoreStored(userId);
        }
        this.broadcastSnapshot();
    }

    private void restoreStored(int userId) {
        for (int attempt = 0; ; attempt++) {
            long clears = this.storedClears.get();
            List<RoomUserVariableRepository.StoredAssignment> stored;
            try {
                stored = this.repository.findByUser(this.room.getId(), userId);
            } catch (SQLException e) {
                LOGGER.error(
                        "Failed to restore wired user variables for room {} and user {}", this.room.getId(), userId, e);
                this.noteUnread(userId);
                break;
            }
            // Without the room's variable boxes every row would look left over, and be deleted.
            if (this.room.isFurniUnread()) {
                this.noteUnread(userId);
                break;
            }

            this.applyRestored(userId, stored);
            // A variable cleared for everyone while we read must not come back from the old rows.
            if (this.storedClears.get() == clears || attempt >= 2) {
                this.unread.remove(userId);
                break;
            }
        }
        this.residents.add(userId);
    }

    private void noteUnread(int userId) {
        this.unread.computeIfAbsent(userId, _ -> new ReadRetry()).failed();
    }

    /**
     * Whether the saved values of this holder are known. After a read that failed they are read again, at most every
     * few seconds; until then no permanent value may be given, as it would replace the saved one.
     */
    private boolean isRead(int userId) {
        ReadRetry retry = this.unread.get(userId);
        if (retry == null) {
            return true;
        }
        if (retry.isDue()) {
            this.restorePermanentAssignments(userId);
        }
        return !this.unread.containsKey(userId);
    }

    private boolean isPermanent(int definitionItemId) {
        WiredExtraUserVariable definition = this.getDefinition(definitionItemId);
        return definition != null && definition.isPermanentAvailability();
    }

    /** Whether the live store answers for this holder: loaded and in the room. */
    boolean isLive(int userId) {
        return this.residents.contains(userId) && UserVariableHolders.isInRoom(this.room, userId);
    }

    /** The users (not pets or bots) the live store answers for. */
    Set<Integer> liveUsers() {
        Set<Integer> users = new HashSet<>();
        for (Integer userId : this.residents) {
            if (userId > 0 && UserVariableHolders.isInRoom(this.room, userId)) {
                users.add(userId);
            }
        }
        return users;
    }

    /** Forgets live values a write left behind for a holder that has gone (its rows stay stored). */
    void dropIfAbsent(int userId) {
        if (!this.residents.contains(userId) && this.activeAssignmentsByUserId.remove(userId) != null) {
            this.broadcastSnapshot();
        }
    }

    /** The custom variable box behind an id, or null. */
    WiredExtraUserVariable definitionOf(int definitionItemId) {
        return this.getDefinition(definitionItemId);
    }

    InteractionWiredExtra definitionExtraOf(int definitionItemId) {
        return this.getDefinitionExtra(definitionItemId);
    }

    private void applyRestored(int userId, List<RoomUserVariableRepository.StoredAssignment> rows) {
        ConcurrentHashMap<Integer, RoomVariableAssignment> restoredAssignments = new ConcurrentHashMap<>();
        List<Integer> staleDefinitionIds = new ArrayList<>();

        for (RoomUserVariableRepository.StoredAssignment stored : rows) {
            int definitionItemId = stored.definitionItemId();
            WiredExtraUserVariable definition = this.getDefinition(definitionItemId);

            if (definition == null || !definition.isPermanentAvailability()) {
                staleDefinitionIds.add(definitionItemId);
                continue;
            }

            int createdAt = normalizeTimestamp(stored.createdAt(), 0);
            int updatedAt = normalizeTimestamp(stored.updatedAt(), createdAt);
            restoredAssignments.put(definitionItemId, new RoomVariableAssignment(stored.value(), createdAt, updatedAt));
        }

        for (Integer definitionItemId : staleDefinitionIds) {
            this.deletePersistentAssignment(userId, definitionItemId);
        }

        if (this.unread.containsKey(userId)) {
            // Read late: the temporary variables given in the meantime stay.
            ConcurrentHashMap<Integer, RoomVariableAssignment> live =
                    this.activeAssignmentsByUserId.computeIfAbsent(userId, _ -> new ConcurrentHashMap<>());
            live.keySet().removeIf(id -> !restoredAssignments.containsKey(id) && this.isPermanent(id));
            live.putAll(restoredAssignments);
        } else if (restoredAssignments.isEmpty()) {
            this.activeAssignmentsByUserId.remove(userId);
        } else {
            this.activeAssignmentsByUserId.put(userId, restoredAssignments);
        }
    }

    public boolean assignVariable(
            User user, WiredExtraUserVariable definition, Integer value, boolean overrideExisting) {
        return definition != null && this.assignVariable(user, definition.getId(), value, overrideExisting);
    }

    public boolean assignVariable(User user, int definitionItemId, Integer value, boolean overrideExisting) {
        if (user == null || user.getUserInfo() == null) {
            return false;
        }

        return this.assignVariable(user.getUserInfo().getId(), definitionItemId, value, overrideExisting);
    }

    /** Gives the variable to a holder (see {@link UserVariableHolders}). */
    public boolean assignVariable(int userId, int definitionItemId, Integer value, boolean overrideExisting) {
        if (!UserVariableHolders.isValid(userId) || definitionItemId <= 0) {
            return false;
        }

        if (WiredPointerVariableSupport.isPointer(this.room, definitionItemId)) {
            // A pointer holds nothing itself; boxes resolve it to the variable it stands for first.
            return false;
        }

        WiredVariableLevelSystemSupport.DerivedDefinition derivedPart =
                WiredVariableLevelSystemSupport.resolveDerivedDefinition(
                        this.room, WiredVariableLevelSystemSupport.TARGET_USER, definitionItemId);
        if (derivedPart != null) {
            return overrideExisting && this.writeDerivedPart(userId, derivedPart, value);
        }

        InteractionWiredExtra extra = this.getDefinitionExtra(definitionItemId);
        WiredVariableDefinitionInfo definitionInfo = this.getDefinitionInfo(definitionItemId);

        if (definitionInfo == null || definitionInfo.isReadOnly()) {
            return false;
        }

        if (this.isPermanent(definitionItemId) && !this.isRead(userId)) {
            return false;
        }

        Integer normalizedValue = definitionInfo.hasValue() ? value : null;
        boolean hadBefore = this.hasVariable(userId, definitionItemId);
        Integer previousValue =
                (definitionInfo.hasValue() && hadBefore) ? this.getCurrentValue(userId, definitionItemId) : null;

        if (WiredQuestVariables.isLinked(extra)) {
            WiredQuestVariables.Managers managers = this.questManagers.get();
            return this.linkedWrite(
                    userId,
                    managers,
                    () -> WiredQuestVariables.give(
                            managers, this.room, extra, userId, normalizedValue, overrideExisting));
        }

        // The per-holder cap also holds for a variable given through a reference or echo box ("From Another Room").
        if (!hadBefore
                && (extra instanceof WiredExtraVariableReference || extra instanceof WiredExtraVariableEcho)
                && !WiredVariableHolderLimit.hasRoomFor(this.heldVariableCount(userId))) {
            WiredVariableHolderLimit.noteRefused(
                    this.room.getId(),
                    holderKindName(userId),
                    UserVariableHolders.idOf(userId),
                    definitionInfo.getName(),
                    definitionItemId);
            return false;
        }

        if (extra instanceof WiredExtraVariableReference reference) {
            boolean changed = WiredVariableReferenceSupport.assignSharedUserVariable(
                    reference, userId, normalizedValue, overrideExisting);
            boolean shouldEmit = changed
                    || (definitionInfo.hasValue()
                            && hadBefore
                            && overrideExisting
                            && Objects.equals(previousValue, normalizedValue));

            if (shouldEmit) {
                boolean hasAfter = this.hasVariable(userId, definitionItemId);
                Integer currentValue =
                        (definitionInfo.hasValue() && hasAfter) ? this.getCurrentValue(userId, definitionItemId) : null;
                this.emitVariableChangedEvents(
                        userId, extra, definitionInfo, hadBefore, previousValue, hasAfter, currentValue);
            }

            if (changed) {
                this.broadcastSnapshot();
            }

            return changed;
        }

        if (extra instanceof WiredExtraVariableEcho echo) {
            boolean changed = echo.assignValue(this.room, userId, normalizedValue, overrideExisting);
            boolean shouldEmit = changed
                    || (definitionInfo.hasValue()
                            && hadBefore
                            && overrideExisting
                            && Objects.equals(previousValue, normalizedValue));

            if (shouldEmit) {
                boolean hasAfter = this.hasVariable(userId, definitionItemId);
                Integer currentValue =
                        (definitionInfo.hasValue() && hasAfter) ? this.getCurrentValue(userId, definitionItemId) : null;
                this.emitVariableChangedEvents(
                        userId, extra, definitionInfo, hadBefore, previousValue, hasAfter, currentValue);
            }

            if (changed) {
                this.broadcastSnapshot();
            }

            return changed;
        }

        ConcurrentHashMap<Integer, RoomVariableAssignment> assignments =
                this.activeAssignmentsByUserId.computeIfAbsent(userId, _ -> new ConcurrentHashMap<>());
        RoomVariableAssignment existingAssignment = assignments.get(definitionItemId);

        if (existingAssignment != null && !overrideExisting) {
            return false;
        }

        // Habbo's cap on different variables per holder (monitor error 6); a value it already holds still changes.
        if (existingAssignment == null && !WiredVariableHolderLimit.hasRoomFor(assignments.size())) {
            WiredVariableHolderLimit.noteRefused(
                    this.room.getId(),
                    holderKindName(userId),
                    UserVariableHolders.idOf(userId),
                    definitionInfo.getName(),
                    definitionItemId);
            return false;
        }

        boolean overwritten = existingAssignment != null && overrideExisting;
        boolean valueChanged = existingAssignment == null
                || !Objects.equals(this.effectiveValue(definitionItemId, existingAssignment), normalizedValue);
        boolean changed = overwritten || valueChanged;

        if (existingAssignment == null || overwritten) {
            int now = this.currentTimestamp.getAsInt();
            assignments.put(definitionItemId, new RoomVariableAssignment(normalizedValue, now, now));
        } else if (valueChanged) {
            existingAssignment.setValue(normalizedValue, this.currentTimestamp.getAsInt());
        }

        WiredExtraUserVariable definition = (WiredExtraUserVariable) extra;

        // A temporary variable has no saved row: rows go when a variable stops being permanent and
        // stale ones on load, so no DELETE per assign.
        if (definition.isPermanentAvailability()) {
            this.upsertPersistentAssignment(userId, definitionItemId, assignments.get(definitionItemId));
        }

        if (changed) {
            if (definition.isSharedAvailability()) {
                RoomVariableAssignment assignment = assignments.get(definitionItemId);
                if (assignment != null) {
                    WiredVariableReferenceSupport.cacheSharedUserAssignment(
                            this.room.getId(),
                            definitionItemId,
                            userId,
                            assignment.getValue(),
                            assignment.getCreatedAt(),
                            assignment.getUpdatedAt());
                }
            } else {
                WiredVariableReferenceSupport.clearSharedUserAssignment(this.room.getId(), definitionItemId, userId);
            }
        }

        if (changed
                || (definitionInfo.hasValue()
                        && hadBefore
                        && overrideExisting
                        && Objects.equals(previousValue, normalizedValue))) {
            boolean hasAfter = this.hasVariable(userId, definitionItemId);
            Integer currentValue =
                    (definitionInfo.hasValue() && hasAfter) ? this.getCurrentValue(userId, definitionItemId) : null;
            this.emitVariableChangedEvents(
                    userId, extra, definitionInfo, hadBefore, previousValue, hasAfter, currentValue);
        }

        if (changed) {
            this.broadcastSnapshot();
        }

        return changed;
    }

    public boolean updateVariableValue(int userId, int definitionItemId, Integer value) {
        if (!UserVariableHolders.isValid(userId) || definitionItemId <= 0) {
            return false;
        }

        if (WiredPointerVariableSupport.isPointer(this.room, definitionItemId)) {
            // A pointer holds nothing itself; boxes resolve it to the variable it stands for first.
            return false;
        }

        WiredVariableLevelSystemSupport.DerivedDefinition derivedPart =
                WiredVariableLevelSystemSupport.resolveDerivedDefinition(
                        this.room, WiredVariableLevelSystemSupport.TARGET_USER, definitionItemId);
        if (derivedPart != null) {
            return this.writeDerivedPart(userId, derivedPart, value);
        }

        InteractionWiredExtra extra = this.getDefinitionExtra(definitionItemId);
        WiredVariableDefinitionInfo definitionInfo = this.getDefinitionInfo(definitionItemId);

        if (definitionInfo == null || !definitionInfo.hasValue() || definitionInfo.isReadOnly()) {
            return false;
        }

        boolean hadBefore = this.hasVariable(userId, definitionItemId);
        Integer previousValue = hadBefore ? this.getCurrentValue(userId, definitionItemId) : null;

        if (WiredQuestVariables.isLinked(extra)) {
            WiredQuestVariables.Managers managers = this.questManagers.get();
            return value != null
                    && hadBefore
                    && this.linkedWrite(
                            userId,
                            managers,
                            () -> WiredQuestVariables.update(managers, this.room, extra, userId, value));
        }

        if (extra instanceof WiredExtraVariableReference reference) {
            boolean changed = WiredVariableReferenceSupport.updateSharedUserVariable(reference, userId, value);
            boolean shouldEmit = changed || (hadBefore && Objects.equals(previousValue, value));

            if (shouldEmit) {
                boolean hasAfter = this.hasVariable(userId, definitionItemId);
                Integer currentValue = hasAfter ? this.getCurrentValue(userId, definitionItemId) : null;
                this.emitVariableChangedEvents(
                        userId, extra, definitionInfo, hadBefore, previousValue, hasAfter, currentValue);
            }

            if (changed) {
                this.broadcastSnapshot();
            }

            return changed;
        }

        if (extra instanceof WiredExtraVariableEcho echo) {
            boolean changed = echo.updateValue(this.room, userId, value);
            boolean shouldEmit = changed || (hadBefore && Objects.equals(previousValue, value));

            if (shouldEmit) {
                boolean hasAfter = this.hasVariable(userId, definitionItemId);
                Integer currentValue = hasAfter ? this.getCurrentValue(userId, definitionItemId) : null;
                this.emitVariableChangedEvents(
                        userId, extra, definitionInfo, hadBefore, previousValue, hasAfter, currentValue);
            }

            if (changed) {
                this.broadcastSnapshot();
            }

            return changed;
        }

        ConcurrentHashMap<Integer, RoomVariableAssignment> assignments = this.activeAssignmentsByUserId.get(userId);

        if (assignments == null) {
            return false;
        }

        RoomVariableAssignment assignment = assignments.get(definitionItemId);

        if (assignment == null) {
            return false;
        }

        Integer normalizedValue = value;
        Integer storedValue = this.effectiveValue(definitionItemId, assignment);
        if (Objects.equals(storedValue, normalizedValue)) {
            this.emitVariableChangedEvents(userId, extra, definitionInfo, true, previousValue, true, storedValue);
            return false;
        }

        assignment.setValue(normalizedValue, this.currentTimestamp.getAsInt());

        WiredExtraUserVariable definition = (WiredExtraUserVariable) extra;

        if (definition.isPermanentAvailability()) {
            this.upsertPersistentAssignment(userId, definitionItemId, assignment);
        }

        if (definition.isSharedAvailability()) {
            WiredVariableReferenceSupport.cacheSharedUserAssignment(
                    this.room.getId(),
                    definitionItemId,
                    userId,
                    assignment.getValue(),
                    assignment.getCreatedAt(),
                    assignment.getUpdatedAt());
        }

        this.emitVariableChangedEvents(
                userId, extra, definitionInfo, hadBefore, previousValue, true, assignment.getValue());
        this.broadcastSnapshot();
        return true;
    }

    public int getCurrentValue(int userId, int definitionItemId) {
        if (!UserVariableHolders.isValid(userId) || definitionItemId <= 0) {
            return 0;
        }

        WiredVariableLevelSystemSupport.DerivedDefinition derivedDefinition =
                WiredVariableLevelSystemSupport.resolveDerivedDefinition(
                        this.room, WiredVariableLevelSystemSupport.TARGET_USER, definitionItemId);
        if (derivedDefinition != null) {
            Integer derivedValue = this.getDerivedValue(userId, derivedDefinition);
            return (derivedValue != null) ? derivedValue : 0;
        }

        InteractionWiredExtra extra = this.getDefinitionExtra(definitionItemId);
        if (extra instanceof WiredExtraVariableReference reference) {
            WiredVariableReferenceSupport.SharedUserAssignment assignment =
                    WiredVariableReferenceSupport.getSharedUserAssignment(reference, userId);
            return (assignment != null && assignment.getValue() != null) ? assignment.getValue() : 0;
        }

        if (extra instanceof WiredExtraVariableEcho echo) {
            return echo.getCurrentValue(this.room, userId);
        }

        if (WiredQuestVariables.isLinked(extra)) {
            Integer value = WiredQuestVariables.value(this.questManagers.get(), this.room, extra, userId);
            return value != null ? value : 0;
        }

        ConcurrentHashMap<Integer, RoomVariableAssignment> assignments = this.activeAssignmentsByUserId.get(userId);

        if (assignments == null) {
            return 0;
        }

        Integer value = this.effectiveValue(definitionItemId, assignments.get(definitionItemId));
        return (value != null) ? value : 0;
    }

    public int getCreatedAt(int userId, int definitionItemId) {
        if (!UserVariableHolders.isValid(userId) || definitionItemId <= 0) {
            return 0;
        }

        WiredVariableLevelSystemSupport.DerivedDefinition derivedDefinition =
                WiredVariableLevelSystemSupport.resolveDerivedDefinition(
                        this.room, WiredVariableLevelSystemSupport.TARGET_USER, definitionItemId);
        if (derivedDefinition != null) {
            RoomVariableAssignment assignment =
                    this.getRawAssignment(userId, derivedDefinition.getBaseDefinitionItemId());
            return (assignment != null) ? assignment.getCreatedAt() : 0;
        }

        InteractionWiredExtra extra = this.getDefinitionExtra(definitionItemId);
        if (extra instanceof WiredExtraVariableReference reference) {
            WiredVariableReferenceSupport.SharedUserAssignment assignment =
                    WiredVariableReferenceSupport.getSharedUserAssignment(reference, userId);
            return assignment != null ? assignment.getCreatedAt() : 0;
        }

        if (extra instanceof WiredExtraVariableEcho echo) {
            return echo.getCreatedAt(this.room, userId);
        }

        if (WiredQuestVariables.isLinked(extra)) {
            return WiredQuestVariables.createdAt(this.questManagers.get(), this.room, extra, userId);
        }

        ConcurrentHashMap<Integer, RoomVariableAssignment> assignments = this.activeAssignmentsByUserId.get(userId);

        if (assignments == null) {
            return 0;
        }

        RoomVariableAssignment assignment = assignments.get(definitionItemId);
        return assignment != null ? assignment.getCreatedAt() : 0;
    }

    public int getUpdatedAt(int userId, int definitionItemId) {
        if (!UserVariableHolders.isValid(userId) || definitionItemId <= 0) {
            return 0;
        }

        WiredVariableLevelSystemSupport.DerivedDefinition derivedDefinition =
                WiredVariableLevelSystemSupport.resolveDerivedDefinition(
                        this.room, WiredVariableLevelSystemSupport.TARGET_USER, definitionItemId);
        if (derivedDefinition != null) {
            RoomVariableAssignment assignment =
                    this.getRawAssignment(userId, derivedDefinition.getBaseDefinitionItemId());
            return (assignment != null) ? assignment.getUpdatedAt() : 0;
        }

        InteractionWiredExtra extra = this.getDefinitionExtra(definitionItemId);
        if (extra instanceof WiredExtraVariableReference reference) {
            WiredVariableReferenceSupport.SharedUserAssignment assignment =
                    WiredVariableReferenceSupport.getSharedUserAssignment(reference, userId);
            return assignment != null ? assignment.getUpdatedAt() : 0;
        }

        if (extra instanceof WiredExtraVariableEcho echo) {
            return echo.getUpdatedAt(this.room, userId);
        }

        if (WiredQuestVariables.isLinked(extra)) {
            return WiredQuestVariables.updatedAt(this.questManagers.get(), this.room, extra, userId);
        }

        ConcurrentHashMap<Integer, RoomVariableAssignment> assignments = this.activeAssignmentsByUserId.get(userId);

        if (assignments == null) {
            return 0;
        }

        RoomVariableAssignment assignment = assignments.get(definitionItemId);
        return assignment != null ? assignment.getUpdatedAt() : 0;
    }

    public boolean hasVariable(int userId, int definitionItemId) {
        if (!UserVariableHolders.isValid(userId) || definitionItemId <= 0) {
            return false;
        }

        WiredVariableLevelSystemSupport.DerivedDefinition derivedDefinition =
                WiredVariableLevelSystemSupport.resolveDerivedDefinition(
                        this.room, WiredVariableLevelSystemSupport.TARGET_USER, definitionItemId);
        if (derivedDefinition != null) {
            return this.getRawAssignment(userId, derivedDefinition.getBaseDefinitionItemId()) != null
                    && (!WiredVariableLevelSystemSupport.isPresencePart(derivedDefinition)
                            || this.getDerivedValue(userId, derivedDefinition) != null);
        }

        InteractionWiredExtra extra = this.getDefinitionExtra(definitionItemId);
        if (extra instanceof WiredExtraVariableReference reference) {
            return WiredVariableReferenceSupport.getSharedUserAssignment(reference, userId) != null;
        }

        if (extra instanceof WiredExtraVariableEcho echo) {
            return echo.hasVariable(this.room, userId);
        }

        if (WiredQuestVariables.isLinked(extra)) {
            return WiredQuestVariables.has(this.questManagers.get(), this.room, extra, userId);
        }

        this.isRead(userId);
        ConcurrentHashMap<Integer, RoomVariableAssignment> assignments = this.activeAssignmentsByUserId.get(userId);

        return assignments != null && assignments.containsKey(definitionItemId);
    }

    public boolean removeVariable(int userId, int definitionItemId) {
        if (!UserVariableHolders.isValid(userId) || definitionItemId <= 0) {
            return false;
        }

        if (WiredPointerVariableSupport.isPointer(this.room, definitionItemId)) {
            // A pointer holds nothing itself; boxes resolve it to the variable it stands for first.
            return false;
        }

        WiredVariableDefinitionInfo definitionInfo = this.getDefinitionInfo(definitionItemId);
        if (definitionInfo == null || definitionInfo.isReadOnly() || this.isDerivedPart(definitionItemId)) {
            return false;
        }

        if (WiredQuestVariables.isLinked(this.getDefinitionExtra(definitionItemId))) {
            // A started quest or an offered daily task cannot be taken back.
            return false;
        }

        boolean hadBefore = this.hasVariable(userId, definitionItemId);
        Integer previousValue =
                (definitionInfo.hasValue() && hadBefore) ? this.getCurrentValue(userId, definitionItemId) : null;

        InteractionWiredExtra extra = this.getDefinitionExtra(definitionItemId);
        if (extra instanceof WiredExtraVariableReference reference) {
            boolean changed = WiredVariableReferenceSupport.removeSharedUserVariable(reference, userId);

            if (changed) {
                this.emitVariableChangedEvents(userId, extra, definitionInfo, hadBefore, previousValue, false, null);
            }

            if (changed) {
                this.broadcastSnapshot();
            }

            return changed;
        }

        if (extra instanceof WiredExtraVariableEcho echo) {
            boolean changed = echo.removeValue(this.room, userId);

            if (changed) {
                boolean hasAfter = this.hasVariable(userId, definitionItemId);
                Integer currentValue =
                        (definitionInfo.hasValue() && hasAfter) ? this.getCurrentValue(userId, definitionItemId) : null;
                this.emitVariableChangedEvents(
                        userId, extra, definitionInfo, hadBefore, previousValue, hasAfter, currentValue);
            }

            if (changed) {
                this.broadcastSnapshot();
            }

            return changed;
        }

        ConcurrentHashMap<Integer, RoomVariableAssignment> assignments = this.activeAssignmentsByUserId.get(userId);

        if (assignments == null) {
            return false;
        }

        if (assignments.remove(definitionItemId) == null) {
            return false;
        }

        if (assignments.isEmpty()) {
            this.activeAssignmentsByUserId.remove(userId, assignments);
        }

        WiredExtraUserVariable definition = this.getDefinition(definitionItemId);
        if (definition == null || definition.isPermanentAvailability()) {
            this.deletePersistentAssignment(userId, definitionItemId);
        }
        if (definition != null && definition.isSharedAvailability()) {
            WiredVariableReferenceSupport.clearSharedUserAssignment(this.room.getId(), definitionItemId, userId);
        }

        this.emitVariableChangedEvents(userId, extra, definitionInfo, hadBefore, previousValue, false, null);
        this.broadcastSnapshot();

        return true;
    }

    public void clearAssignmentsForUser(int userId) {
        if (!UserVariableHolders.isValid(userId)) {
            return;
        }

        this.residents.remove(userId);
        this.unread.remove(userId);
        this.room.getArrayVariableManager().clearAssignmentsForUser(userId);
        if (this.activeAssignmentsByUserId.remove(userId) != null) {
            this.broadcastSnapshot();
        }
    }

    /**
     * Takes the variable away from every user that holds it, in the room and in storage, and
     * tells the wired about each loss. The definition itself stays: the box is still on the floor.
     * Answers how many holders lost it.
     */
    public int clearAllAssignments(int definitionItemId) {
        WiredVariableDefinitionInfo definitionInfo = this.getDefinitionInfo(definitionItemId);
        if (definitionInfo == null || definitionInfo.isReadOnly()) return 0;

        if (this.getDefinitionExtra(definitionItemId)
                        instanceof polaris.hotel.wired.arrays.WiredArrayVariableDefinition array
                && array.isArray()) {
            List<Integer> owners = this.room.getArrayVariableManager().clearAllAssignments(array);
            for (Integer ownerId : owners)
                this.emitVariableChangedEvent(ownerId, definitionItemId, false, true, null, false, null);
            this.broadcastSnapshot();
            return owners.size();
        }

        // Stored rows first, then the live values: a user loading meanwhile reads again (see restoreStored).
        this.deletePersistentAssignmentsForDefinition(definitionItemId);
        Map<Integer, Integer> previousValues = new LinkedHashMap<>();
        for (Map.Entry<Integer, ConcurrentHashMap<Integer, RoomVariableAssignment>> entry :
                this.activeAssignmentsByUserId.entrySet()) {
            ConcurrentHashMap<Integer, RoomVariableAssignment> assignments = entry.getValue();
            RoomVariableAssignment assignment = assignments.remove(definitionItemId);
            if (assignment == null) continue;

            previousValues.put(
                    entry.getKey(),
                    definitionInfo.hasValue() ? this.effectiveValue(definitionItemId, assignment) : null);
            if (assignments.isEmpty()) this.activeAssignmentsByUserId.remove(entry.getKey(), assignments);
        }

        // Other rooms read a shared variable from the cache: it must not keep the values just taken away.
        WiredExtraUserVariable definition = this.getDefinition(definitionItemId);
        if (definition != null && definition.isSharedAvailability()) {
            WiredVariableReferenceSupport.clearSharedUserDefinition(this.room.getId(), definitionItemId);
        }

        for (Map.Entry<Integer, Integer> entry : previousValues.entrySet()) {
            this.emitVariableChangedEvent(
                    entry.getKey(), definitionItemId, definitionInfo.hasValue(), true, entry.getValue(), false, null);
        }
        if (!previousValues.isEmpty()) this.broadcastSnapshot();
        return previousValues.size();
    }

    /** How many different variables of this room the holder holds directly (the cap's count). */
    private int heldVariableCount(int userId) {
        Map<Integer, RoomVariableAssignment> assignments = this.activeAssignmentsByUserId.get(userId);
        return assignments == null ? 0 : assignments.size();
    }

    public void removeDefinition(int definitionItemId) {
        this.deletePersistentAssignmentsForDefinition(definitionItemId);
        boolean changed = false;

        for (Map.Entry<Integer, ConcurrentHashMap<Integer, RoomVariableAssignment>> entry :
                this.activeAssignmentsByUserId.entrySet()) {
            ConcurrentHashMap<Integer, RoomVariableAssignment> assignments = entry.getValue();
            if (assignments.remove(definitionItemId) != null) {
                changed = true;
            }

            if (assignments.isEmpty()) {
                this.activeAssignmentsByUserId.remove(entry.getKey(), assignments);
            }
        }

        // A picked-up box has already left the room's wired list, so it can no longer be looked up: clear the
        // shared cache then too, or other rooms keep reading its old values.
        WiredExtraUserVariable definition = this.getDefinition(definitionItemId);
        if (definition == null || definition.isSharedAvailability()) {
            WiredVariableReferenceSupport.clearSharedUserDefinition(this.room.getId(), definitionItemId);
        }

        if (changed) {
            this.broadcastSnapshot();
            return;
        }

        this.broadcastSnapshot();
    }

    public void handleDefinitionUpdated(WiredExtraUserVariable definition) {
        if (definition == null) {
            return;
        }

        if (definition.isArrayDeclared()) {
            this.removeDefinition(definition.getId());
            return;
        }

        if (!definition.isPermanentAvailability()) {
            this.deletePersistentAssignmentsForDefinition(definition.getId());
        } else {
            for (Map.Entry<Integer, ConcurrentHashMap<Integer, RoomVariableAssignment>> entry :
                    this.activeAssignmentsByUserId.entrySet()) {
                RoomVariableAssignment assignment = entry.getValue().get(definition.getId());

                if (assignment == null) continue;

                this.upsertPersistentAssignment(entry.getKey(), definition.getId(), assignment);
            }
        }

        if (definition.isSharedAvailability()) {
            for (Map.Entry<Integer, ConcurrentHashMap<Integer, RoomVariableAssignment>> entry :
                    this.activeAssignmentsByUserId.entrySet()) {
                RoomVariableAssignment assignment = entry.getValue().get(definition.getId());

                if (assignment == null) {
                    continue;
                }

                WiredVariableReferenceSupport.cacheSharedUserAssignment(
                        this.room.getId(),
                        definition.getId(),
                        entry.getKey(),
                        assignment.getValue(),
                        assignment.getCreatedAt(),
                        assignment.getUpdatedAt());
            }
        } else {
            WiredVariableReferenceSupport.clearSharedUserDefinition(this.room.getId(), definition.getId());
        }

        this.broadcastSnapshot();
    }

    public boolean hasAssignmentsForDefinition(int definitionItemId) {
        if (definitionItemId <= 0) return false;
        for (ConcurrentHashMap<Integer, RoomVariableAssignment> assignments : this.activeAssignmentsByUserId.values()) {
            if (assignments.containsKey(definitionItemId)) return true;
        }
        try {
            return this.repository.hasDefinition(this.room.getId(), definitionItemId);
        } catch (SQLException exception) {
            LOGGER.error(
                    "Failed to inspect wired user variable {} in room {}",
                    definitionItemId,
                    this.room.getId(),
                    exception);
            throw new IllegalArgumentException("Unable to verify whether this variable contains stored values.");
        }
    }

    public Snapshot createSnapshot() {
        List<DefinitionEntry> definitions = new ArrayList<>();
        Map<Integer, DefinitionEntry> definitionsById = new LinkedHashMap<>();
        List<Integer> derivedDefinitionIds = new ArrayList<>();

        for (WiredVariableDefinitionInfo definition : this.getAllDefinitionInfos()) {
            DefinitionEntry entry = new DefinitionEntry(
                    definition.getItemId(),
                    definition.getName(),
                    definition.hasValue() && !definition.isArray(),
                    definition.getAvailability(),
                    definition.isTextConnected(),
                    definition.isReadOnly());
            definitions.add(entry);
            definitionsById.put(entry.getItemId(), entry);

            if (WiredVariableLevelSystemSupport.resolveDerivedDefinition(
                            this.room, WiredVariableLevelSystemSupport.TARGET_USER, definition.getItemId())
                    != null) {
                derivedDefinitionIds.add(definition.getItemId());
            }
        }

        List<UserAssignmentsEntry> users = new ArrayList<>();
        List<WiredExtraVariableReference> userReferences = this.getUserReferences();
        List<WiredExtraVariableEcho> userEchoes = this.getUserEchoes();
        List<InteractionWiredExtra> linkedQuestVariables = this.getLinkedQuestVariables();
        WiredQuestVariables.Managers questManagers = linkedQuestVariables.isEmpty() ? null : this.questManagers.get();
        Set<Integer> userIds = new HashSet<>();
        userIds.addAll(this.activeAssignmentsByUserId.keySet());

        for (User user : this.room.getCurrentUsers().values()) {
            if (user != null) {
                userIds.add(user.getUserInfo().getId());
            }
        }

        for (Integer userId : userIds) {
            List<AssignmentEntry> assignments = new ArrayList<>();
            ConcurrentHashMap<Integer, RoomVariableAssignment> localAssignments =
                    this.activeAssignmentsByUserId.get(userId);

            if (localAssignments != null) {
                for (Map.Entry<Integer, RoomVariableAssignment> assignmentEntry : localAssignments.entrySet()) {
                    if (!definitionsById.containsKey(assignmentEntry.getKey())) {
                        continue;
                    }

                    assignments.add(new AssignmentEntry(
                            assignmentEntry.getKey(),
                            this.effectiveValue(assignmentEntry.getKey(), assignmentEntry.getValue()),
                            assignmentEntry.getValue().getCreatedAt(),
                            assignmentEntry.getValue().getUpdatedAt()));
                }
            }

            for (WiredExtraVariableReference reference : userReferences) {
                if (!definitionsById.containsKey(reference.getId())) {
                    continue;
                }

                WiredVariableReferenceSupport.SharedUserAssignment assignment =
                        WiredVariableReferenceSupport.getSharedUserAssignment(reference, userId);
                if (assignment == null) {
                    continue;
                }

                assignments.add(new AssignmentEntry(
                        reference.getId(),
                        assignment.getValue(),
                        assignment.getCreatedAt(),
                        assignment.getUpdatedAt()));
            }

            for (WiredExtraVariableEcho echo : userEchoes) {
                if (!definitionsById.containsKey(echo.getId()) || !echo.hasVariable(this.room, userId)) {
                    continue;
                }

                assignments.add(new AssignmentEntry(
                        echo.getId(),
                        echo.getCurrentValue(this.room, userId),
                        echo.getCreatedAt(this.room, userId),
                        echo.getUpdatedAt(this.room, userId)));
            }

            for (InteractionWiredExtra linked : linkedQuestVariables) {
                Integer value = WiredQuestVariables.value(questManagers, this.room, linked, userId);
                if (value == null || !definitionsById.containsKey(linked.getId())) {
                    continue;
                }

                assignments.add(new AssignmentEntry(
                        linked.getId(),
                        value,
                        WiredQuestVariables.createdAt(questManagers, this.room, linked, userId),
                        WiredQuestVariables.updatedAt(questManagers, this.room, linked, userId)));
            }

            for (Integer derivedDefinitionId : derivedDefinitionIds) {
                if (!this.hasVariable(userId, derivedDefinitionId)) {
                    continue;
                }

                assignments.add(new AssignmentEntry(
                        derivedDefinitionId,
                        this.getCurrentValue(userId, derivedDefinitionId),
                        this.getCreatedAt(userId, derivedDefinitionId),
                        this.getUpdatedAt(userId, derivedDefinitionId)));
            }

            assignments.sort(Comparator.comparingInt(AssignmentEntry::getVariableItemId));

            if (!assignments.isEmpty()) {
                users.add(new UserAssignmentsEntry(userId, assignments));
            }
        }

        users.sort(Comparator.comparingInt(UserAssignmentsEntry::getUserId));

        return new Snapshot(this.room.getId(), definitions, users);
    }

    public void sendSnapshot(User user) {
        if (user == null || user.getClient() == null || !this.room.canInspectWired(user)) {
            return;
        }

        RoomVariableChanges.sendSnapshot(this.room, user);
    }

    /** Grows on every change to the room's user variables, saved rows of absent users included. */
    public long getChangeVersion() {
        return this.changeVersion.get();
    }

    /** A saved row changed without the live store noticing (a write for a user who is not in the room). */
    void noteSavedChange() {
        this.changeVersion.incrementAndGet();
    }

    public void requestBroadcast() {
        this.changeVersion.incrementAndGet();
        RoomVariableChanges.scheduleBroadcast(
                this.room, this.broadcastRequested, Emulator.getThreading(), this::broadcastSnapshotRaw);
    }

    public void broadcastSnapshot() {
        this.requestBroadcast();
    }

    public void broadcastSnapshotRaw() {
        RoomVariableChanges.broadcastSnapshot(this.room);
    }

    public Collection<WiredExtraUserVariable> getDefinitions() {
        if (this.room.getRoomSpecialTypes() == null) {
            return Collections.emptyList();
        }

        Collection<InteractionWiredExtra> extras =
                this.room.getRoomSpecialTypes().getExtras();
        List<WiredExtraUserVariable> result = new ArrayList<>();

        for (InteractionWiredExtra extra : extras) {
            if (extra instanceof WiredExtraUserVariable definition) {

                if (!hasVisibleDefinitionName(definition.getVariableName())) {
                    continue;
                }

                result.add(definition);
            }
        }

        result.sort(Comparator.comparing(WiredExtraUserVariable::getVariableName, String.CASE_INSENSITIVE_ORDER)
                .thenComparingInt(WiredExtraUserVariable::getId));
        return result;
    }

    public Collection<WiredVariableDefinitionInfo> getAllDefinitionInfos() {
        List<WiredVariableDefinitionInfo> result = new ArrayList<>();
        List<WiredVariableDefinitionInfo> baseDefinitions = new ArrayList<>();

        for (WiredExtraUserVariable definition : this.getDefinitions()) {
            baseDefinitions.add(new WiredVariableDefinitionInfo(
                    definition.getId(),
                    definition.getVariableName(),
                    definition.hasValue(),
                    definition.getAvailability(),
                    WiredVariableTextConnectorSupport.isTextConnected(this.room, definition),
                    false,
                    definition.isArray()));
        }

        for (WiredExtraVariableReference reference : this.getUserReferences()) {
            baseDefinitions.add(new WiredVariableDefinitionInfo(
                    reference.getId(),
                    reference.getVariableName(),
                    reference.hasValue(),
                    reference.getAvailability(),
                    WiredVariableTextConnectorSupport.isTextConnected(this.room, reference),
                    reference.isReadOnly()));
        }

        for (WiredExtraVariableEcho echo : this.getUserEchoes()) {
            baseDefinitions.add(echo.createDefinitionInfo(this.room));
        }

        result.addAll(baseDefinitions);
        // A linked quest, quest chain or daily task variable has no parts; the box would otherwise find itself.
        for (InteractionWiredExtra linked : this.getLinkedQuestVariables()) {
            result.add(WiredQuestVariables.definitionInfo(linked));
        }
        result.addAll(WiredPointerVariableSupport.definitionInfos(this.room, WiredVariableTargets.OFFICIAL_USER));

        for (WiredVariableDefinitionInfo definition : baseDefinitions) {
            result.addAll(WiredVariableLevelSystemSupport.getDerivedDefinitions(
                    this.room,
                    WiredVariableLevelSystemSupport.TARGET_USER,
                    this.getDefinitionExtra(definition.getItemId()),
                    definition));
        }

        result.sort(Comparator.comparing(WiredVariableDefinitionInfo::getName, String.CASE_INSENSITIVE_ORDER)
                .thenComparingInt(WiredVariableDefinitionInfo::getItemId));
        return result;
    }

    public boolean hasDefinition(int definitionItemId) {
        return this.getDefinitionInfo(definitionItemId) != null;
    }

    public WiredVariableDefinitionInfo getDefinitionInfo(int definitionItemId) {
        InteractionWiredExtra extra = this.getDefinitionExtra(definitionItemId);

        if (extra instanceof WiredExtraUserVariable definition) {

            if (!hasVisibleDefinitionName(definition.getVariableName())) {
                return null;
            }

            return new WiredVariableDefinitionInfo(
                    definition.getId(),
                    definition.getVariableName(),
                    definition.hasValue() && !definition.isArray(),
                    definition.getAvailability(),
                    WiredVariableTextConnectorSupport.isTextConnected(this.room, definition),
                    false,
                    definition.isArray());
        }

        if (extra instanceof WiredExtraVariableReference reference && reference.isUserReference()) {

            if (!hasVisibleDefinitionName(reference.getVariableName())) {
                return null;
            }

            return new WiredVariableDefinitionInfo(
                    reference.getId(),
                    reference.getVariableName(),
                    reference.hasValue(),
                    reference.getAvailability(),
                    WiredVariableTextConnectorSupport.isTextConnected(this.room, reference),
                    reference.isReadOnly());
        }

        if (extra instanceof WiredExtraVariableEcho echo && echo.isUserEcho()) {
            WiredVariableDefinitionInfo info = echo.createDefinitionInfo(this.room);
            return (info != null && hasVisibleDefinitionName(info.getName())) ? info : null;
        }

        if (extra instanceof WiredExtraPointerVariable) {
            return WiredPointerVariableSupport.definitionInfo(
                    this.room, definitionItemId, WiredVariableTargets.OFFICIAL_USER);
        }

        if (WiredQuestVariables.isLinked(extra)) {
            return WiredQuestVariables.definitionInfo(extra);
        }

        return WiredVariableLevelSystemSupport.getDerivedDefinitionInfo(
                this.room, WiredVariableLevelSystemSupport.TARGET_USER, definitionItemId);
    }

    private WiredExtraUserVariable getDefinition(int definitionItemId) {
        InteractionWiredExtra extra = this.getDefinitionExtra(definitionItemId);

        if (!(extra instanceof WiredExtraUserVariable)) {
            return null;
        }

        return (WiredExtraUserVariable) extra;
    }

    private InteractionWiredExtra getDefinitionExtra(int definitionItemId) {
        if (this.room.getRoomSpecialTypes() == null || definitionItemId <= 0) {
            return null;
        }

        return this.room.getRoomSpecialTypes().getExtra(definitionItemId);
    }

    private List<WiredExtraVariableReference> getUserReferences() {
        if (this.room.getRoomSpecialTypes() == null) {
            return Collections.emptyList();
        }

        List<WiredExtraVariableReference> result = new ArrayList<>();

        for (InteractionWiredExtra extra : this.room.getRoomSpecialTypes().getExtras()) {
            if (extra instanceof WiredExtraVariableReference reference && reference.isUserReference()) {

                if (!hasVisibleDefinitionName(reference.getVariableName())) {
                    continue;
                }

                result.add(reference);
            }
        }

        result.sort(Comparator.comparing(WiredExtraVariableReference::getVariableName, String.CASE_INSENSITIVE_ORDER)
                .thenComparingInt(WiredExtraVariableReference::getId));
        return result;
    }

    private List<WiredExtraVariableEcho> getUserEchoes() {
        if (this.room.getRoomSpecialTypes() == null) {
            return Collections.emptyList();
        }

        List<WiredExtraVariableEcho> result = new ArrayList<>();

        for (InteractionWiredExtra extra : this.room.getRoomSpecialTypes().getExtras()) {
            if (extra instanceof WiredExtraVariableEcho echo && echo.isUserEcho()) {

                if (!hasVisibleDefinitionName(echo.getVariableName())) {
                    continue;
                }

                result.add(echo);
            }
        }

        result.sort(Comparator.comparing(WiredExtraVariableEcho::getVariableName, String.CASE_INSENSITIVE_ORDER)
                .thenComparingInt(WiredExtraVariableEcho::getId));
        return result;
    }

    /** The quest, quest chain and daily task boxes that are variables of their own (see {@link WiredQuestVariables}). */
    private List<InteractionWiredExtra> getLinkedQuestVariables() {
        if (this.room.getRoomSpecialTypes() == null) {
            return Collections.emptyList();
        }

        List<InteractionWiredExtra> result = new ArrayList<>();
        for (InteractionWiredExtra extra : this.room.getRoomSpecialTypes().getExtras()) {
            if (WiredQuestVariables.isLinked(extra)) {
                result.add(extra);
            }
        }

        result.sort(Comparator.comparingInt(InteractionWiredExtra::getId));
        return result;
    }

    /**
     * A wired write to a linked variable. Every linked variable of the user in this room is watched around it, so a
     * write that also moves another one (a quest completing a chain step, a daily task counting the completion) is
     * heard for each, once.
     */
    private boolean linkedWrite(
            int userId, WiredQuestVariables.Managers managers, java.util.function.BooleanSupplier write) {
        Runnable announce = WiredQuestVariables.watch(this, this.room, userId, managers);
        try {
            return write.getAsBoolean();
        } finally {
            announce.run();
        }
    }

    /**
     * A linked quest, quest chain or daily task variable may have moved (see {@link WiredQuestVariables}): fires
     * Variable Changed and refreshes the variables' snapshot when the holder's value differs from the one given. True
     * when it did.
     */
    public boolean linkedVariableChanged(int userId, int definitionItemId, boolean hadBefore, Integer previousValue) {
        InteractionWiredExtra extra = this.getDefinitionExtra(definitionItemId);
        WiredVariableDefinitionInfo definitionInfo = this.getDefinitionInfo(definitionItemId);
        if (!WiredQuestVariables.isLinked(extra) || definitionInfo == null) {
            return false;
        }

        boolean hasAfter = this.hasVariable(userId, definitionItemId);
        Integer currentValue = hasAfter ? this.getCurrentValue(userId, definitionItemId) : null;
        if (hadBefore == hasAfter && Objects.equals(previousValue, currentValue)) {
            return false;
        }

        this.emitVariableChangedEvents(userId, extra, definitionInfo, hadBefore, previousValue, hasAfter, currentValue);
        this.broadcastSnapshot();
        return true;
    }

    private static boolean hasVisibleDefinitionName(String name) {
        return name != null && !name.trim().isEmpty();
    }

    private RoomVariableAssignment getRawAssignment(int userId, int definitionItemId) {
        if (!UserVariableHolders.isValid(userId) || definitionItemId <= 0) {
            return null;
        }

        InteractionWiredExtra extra = this.getDefinitionExtra(definitionItemId);
        if (extra instanceof WiredExtraVariableReference reference) {
            WiredVariableReferenceSupport.SharedUserAssignment assignment =
                    WiredVariableReferenceSupport.getSharedUserAssignment(reference, userId);
            return (assignment != null)
                    ? new RoomVariableAssignment(
                            assignment.getValue(), assignment.getCreatedAt(), assignment.getUpdatedAt())
                    : null;
        }

        if (extra instanceof WiredExtraVariableEcho echo) {
            if (!echo.hasVariable(this.room, userId)) {
                return null;
            }

            return new RoomVariableAssignment(
                    echo.getCurrentValue(this.room, userId),
                    echo.getCreatedAt(this.room, userId),
                    echo.getUpdatedAt(this.room, userId));
        }

        ConcurrentHashMap<Integer, RoomVariableAssignment> assignments = this.activeAssignmentsByUserId.get(userId);
        return (assignments != null) ? assignments.get(definitionItemId) : null;
    }

    private Integer getDerivedValue(int userId, WiredVariableLevelSystemSupport.DerivedDefinition derivedDefinition) {
        RoomVariableAssignment base = this.getRawAssignment(userId, derivedDefinition.getBaseDefinitionItemId());
        if (base == null) {
            return null;
        }

        return WiredVariableLevelSystemSupport.getDerivedValue(
                this.room,
                derivedDefinition.getLevelSystem(),
                derivedDefinition.getSubvariableType(),
                this.effectiveValue(derivedDefinition.getBaseDefinitionItemId(), base),
                base.getCreatedAt(),
                base.getUpdatedAt());
    }

    private boolean isDerivedPart(int definitionItemId) {
        return WiredVariableLevelSystemSupport.resolveDerivedDefinition(
                        this.room, WiredVariableLevelSystemSupport.TARGET_USER, definitionItemId)
                != null;
    }

    /**
     * Writes a value-mode Time Utilities part: the parent moves by the part's difference, and the parent's
     * own write fires Variable Changed for the parent and each part. A holder without the parent gets nothing.
     */
    private boolean writeDerivedPart(
            int userId, WiredVariableLevelSystemSupport.DerivedDefinition derivedPart, Integer partValue) {
        int baseId = derivedPart.getBaseDefinitionItemId();
        if (partValue == null || !derivedPart.isWritable() || !this.hasVariable(userId, baseId)) {
            return false;
        }

        Integer baseValue = WiredVariableLevelSystemSupport.writeDerivedValue(
                this.room, derivedPart, this.getCurrentValue(userId, baseId), partValue);
        return baseValue != null && this.updateVariableValue(userId, baseId, baseValue);
    }

    private Integer effectiveValue(int definitionItemId, RoomVariableAssignment assignment) {
        if (assignment == null) {
            return null;
        }

        return WiredDailyTaskSupport.effectiveValue(
                this.room,
                this.getDefinitionExtra(definitionItemId),
                assignment.getValue(),
                assignment.getUpdatedAt(),
                this.currentTimestamp.getAsInt());
    }

    private void emitVariableChangedEvents(
            int userId,
            InteractionWiredExtra definitionExtra,
            WiredVariableDefinitionInfo definitionInfo,
            boolean existedBefore,
            Integer previousValue,
            boolean existsAfter,
            Integer currentValue) {
        if (definitionInfo == null) {
            return;
        }

        this.emitVariableChangedEvent(
                userId,
                definitionInfo.getItemId(),
                definitionInfo.hasValue(),
                existedBefore,
                previousValue,
                existsAfter,
                currentValue);
        // A shared variable (or a reference to one) is heard in the other rooms too, as "another room".
        if (!WiredVariableGiveScope.suppresses(existedBefore, previousValue, existsAfter, currentValue)) {
            WiredSharedVariableChanges.userVariableChanged(
                    this.room,
                    definitionExtra,
                    userId,
                    WiredVariableGiveScope.created(existedBefore, existsAfter),
                    existedBefore && !existsAfter,
                    RoomVariableChanges.changeKind(
                            definitionInfo.hasValue(), existedBefore, previousValue, existsAfter, currentValue),
                    previousValue == null ? 0L : previousValue,
                    currentValue == null ? 0L : currentValue);
        }

        RoomVariableChanges.emitDerivedChanges(
                this.room,
                WiredVariableLevelSystemSupport.TARGET_USER,
                definitionExtra,
                definitionInfo,
                existedBefore,
                previousValue,
                existsAfter,
                currentValue,
                () -> this.getRawAssignment(userId, definitionInfo.getItemId()),
                (partItemId, hasValue, partBefore, partPrevious, partAfter, partCurrent) ->
                        this.emitVariableChangedEvent(
                                userId, partItemId, hasValue, partBefore, partPrevious, partAfter, partCurrent));
    }

    private void emitVariableChangedEvent(
            int userId,
            int definitionItemId,
            boolean hasValue,
            boolean existedBefore,
            Integer previousValue,
            boolean existsAfter,
            Integer currentValue) {
        if (WiredVariableGiveScope.suppresses(existedBefore, previousValue, existsAfter, currentValue)) return;

        boolean created = WiredVariableGiveScope.created(existedBefore, existsAfter);
        boolean deleted = existedBefore && !existsAfter;
        WiredEvent.VariableChangeKind changeKind =
                RoomVariableChanges.changeKind(hasValue, existedBefore, previousValue, existsAfter, currentValue);

        if (!created && !deleted && changeKind == WiredEvent.VariableChangeKind.NONE) {
            return;
        }

        WiredManager.triggerUserVariableChanged(
                this.room,
                userId,
                definitionItemId,
                created,
                deleted,
                changeKind,
                previousValue == null ? 0L : previousValue,
                currentValue == null ? 0L : currentValue);
    }

    private void upsertPersistentAssignment(int userId, int definitionItemId, RoomVariableAssignment assignment) {
        try {
            int now = this.currentTimestamp.getAsInt();
            this.repository.upsert(
                    this.room.getId(),
                    userId,
                    definitionItemId,
                    assignment != null ? assignment.getValue() : null,
                    assignment != null ? assignment.getCreatedAt() : now,
                    assignment != null ? assignment.getUpdatedAt() : now);
        } catch (SQLException e) {
            LOGGER.error(
                    "Failed to store permanent wired user variable for room {}, user {}, item {}",
                    this.room.getId(),
                    userId,
                    definitionItemId,
                    e);
        }
    }

    private void deletePersistentAssignment(int userId, int definitionItemId) {
        try {
            this.repository.delete(this.room.getId(), userId, definitionItemId);
        } catch (SQLException e) {
            LOGGER.error(
                    "Failed to delete permanent wired user variable for room {}, user {}, item {}",
                    this.room.getId(),
                    userId,
                    definitionItemId,
                    e);
        }
    }

    private void deletePersistentAssignmentsForDefinition(int definitionItemId) {
        try {
            this.repository.deleteDefinition(this.room.getId(), definitionItemId);
            this.storedClears.incrementAndGet();
        } catch (SQLException e) {
            LOGGER.error(
                    "Failed to delete permanent wired user variables for room {} and item {}",
                    this.room.getId(),
                    definitionItemId,
                    e);
        }
    }

    public static class Snapshot {
        private final int roomId;
        private final List<DefinitionEntry> definitions;
        private final List<UserAssignmentsEntry> users;

        public Snapshot(int roomId, List<DefinitionEntry> definitions, List<UserAssignmentsEntry> users) {
            this.roomId = roomId;
            this.definitions = definitions;
            this.users = users;
        }

        public int getRoomId() {
            return roomId;
        }

        public List<DefinitionEntry> getDefinitions() {
            return definitions;
        }

        public List<UserAssignmentsEntry> getUsers() {
            return users;
        }
    }

    public static class DefinitionEntry {
        private final int itemId;
        private final String name;
        private final boolean hasValue;
        private final int availability;
        private final boolean textConnected;
        private final boolean readOnly;

        public DefinitionEntry(
                int itemId, String name, boolean hasValue, int availability, boolean textConnected, boolean readOnly) {
            this.itemId = itemId;
            this.name = name;
            this.hasValue = hasValue;
            this.availability = availability;
            this.textConnected = textConnected;
            this.readOnly = readOnly;
        }

        public int getItemId() {
            return itemId;
        }

        public String getName() {
            return name;
        }

        public boolean hasValue() {
            return hasValue;
        }

        public int getAvailability() {
            return availability;
        }

        public boolean isTextConnected() {
            return this.textConnected;
        }

        public boolean isReadOnly() {
            return this.readOnly;
        }
    }

    public static class UserAssignmentsEntry {
        private final int userId;
        private final List<AssignmentEntry> assignments;

        public UserAssignmentsEntry(int userId, List<AssignmentEntry> assignments) {
            this.userId = userId;
            this.assignments = assignments;
        }

        public int getUserId() {
            return userId;
        }

        public List<AssignmentEntry> getAssignments() {
            return assignments;
        }
    }

    public static class AssignmentEntry {
        private final int variableItemId;
        private final Integer value;
        private final int createdAt;
        private final int updatedAt;

        public AssignmentEntry(int variableItemId, Integer value, int createdAt, int updatedAt) {
            this.variableItemId = variableItemId;
            this.value = value;
            this.createdAt = createdAt;
            this.updatedAt = updatedAt;
        }

        public int getVariableItemId() {
            return variableItemId;
        }

        public boolean hasValue() {
            return value != null;
        }

        public Integer getValue() {
            return value;
        }

        public int getCreatedAt() {
            return createdAt;
        }

        public int getUpdatedAt() {
            return updatedAt;
        }
    }

    private int normalizeTimestamp(int value, int fallback) {
        if (value > 0) return value;
        if (fallback > 0) return fallback;
        return this.currentTimestamp.getAsInt();
    }
}
