package polaris.hotel.wired.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import polaris.WiredCompatibilityDiagnostics;
import polaris.hotel.items.interactions.InteractionWiredEffect;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.api.IWiredEffect;
import polaris.hotel.wiredofficial.WiredContextMenus;

public final class WiredSourceUtil {
    public static final int SOURCE_TRIGGER = 0;
    /** The user a bot reached; only under a Bot Reaches User trigger. */
    public static final int SOURCE_REACHED_USER = 10;

    public static final int SOURCE_CLICKED_USER = 11;
    public static final int SOURCE_SELECTED = 100;
    public static final int SOURCE_SELECTOR = 200;
    public static final int SOURCE_SIGNAL = 201;

    private WiredSourceUtil() {}

    /**
     * "Use the triggering item" means the furni the event happened on, and falls back to the wired
     * trigger box when the event has no furni of its own.
     *
     * <p>Twenty of the thirty-four events carry no source item - says, enters room, game starts, team
     * wins, dances, key presses - so without that fallback the option resolved to an empty list and
     * every furni effect built on one of those triggers did nothing at all, with no way to see why.
     * The selectors already asked for the fallback through {@link #resolveItemsRaw}; effects and
     * conditions now get the same answer to the same question.
     *
     * <p>Nothing that works today changes: the fourteen events that do carry a furni still resolve to
     * it. Removing furni is safe here because that effect refuses to touch any wired furni at all.
     */
    public static List<UserItem> resolveItems(WiredContext ctx, int sourceType, Collection<UserItem> selectedItems) {
        List<UserItem> resolvedItems = resolveItemsInternal(ctx, sourceType, selectedItems, true);

        if (ctx == null) {
            return resolvedItems;
        }

        // The filter add-ons narrow what the selectors picked (applied once after them), never another source.
        List<UserItem> filtered = resolvedItems;

        if (filtered.isEmpty() && ctx.state() != null) {
            ctx.state().noteUnresolvedFurniSource(sourceType);
        }

        return filtered;
    }

    public static List<UserItem> resolveItemsRaw(WiredContext ctx, int sourceType, Collection<UserItem> selectedItems) {
        return resolveItemsInternal(ctx, sourceType, selectedItems, true);
    }

    public static List<RoomUnit> resolveUsers(WiredContext ctx, int sourceType) {
        return resolveUsers(ctx, sourceType, null);
    }

    public static List<RoomUnit> resolveUsers(WiredContext ctx, int sourceType, Collection<RoomUnit> selectedUsers) {
        List<RoomUnit> resolvedUsers = resolveUsersInternal(ctx, sourceType, selectedUsers);

        if (ctx == null) {
            return resolvedUsers;
        }

        // The filter add-ons narrow what the selectors picked (applied once after them), never another source.
        List<RoomUnit> filtered = resolvedUsers;

        if (filtered.isEmpty() && ctx.state() != null) {
            ctx.state().noteUnresolvedUserSource(sourceType);
        }

        return filtered;
    }

    public static List<RoomUnit> resolveUsersRaw(WiredContext ctx, int sourceType) {
        return resolveUsersRaw(ctx, sourceType, null);
    }

    public static List<RoomUnit> resolveUsersRaw(WiredContext ctx, int sourceType, Collection<RoomUnit> selectedUsers) {
        return resolveUsersInternal(ctx, sourceType, selectedUsers);
    }

    public static boolean isDefaultUserSource(int value) {
        switch (value) {
            case SOURCE_TRIGGER:
            case SOURCE_REACHED_USER:
            case SOURCE_CLICKED_USER:
            case SOURCE_SELECTOR:
            case SOURCE_SIGNAL:
                return true;
            default:
                return false;
        }
    }

    public static boolean isSelectableUserSource(int value) {
        return value == SOURCE_SELECTED || isDefaultUserSource(value);
    }

    public static List<UserItem> resolveSelectorItems(WiredContext ctx, boolean includeWiredItems) {
        if (ctx == null) {
            return Collections.emptyList();
        }

        if (!includeWiredItems) {
            return resolveItems(ctx, SOURCE_SELECTOR, null);
        }

        WiredContext selectorContext = executeSelectors(cloneSelectorContext(ctx, true));

        if (selectorContext == null || !selectorContext.targets().isItemsModifiedBySelector()) {
            return Collections.emptyList();
        }

        return new ArrayList<>(selectorContext.targets().items());
    }

    private static WiredTargets getSelectorTargets(WiredContext ctx) {
        if (ctx == null) {
            return new WiredTargets();
        }

        if (ctx.targets().isItemsModifiedBySelector() || ctx.targets().isUsersModifiedBySelector()) {
            return ctx.targets();
        }

        WiredContext selectorContext = executeSelectors(ctx);

        if (selectorContext == null) {
            return ctx.targets();
        }

        if (selectorContext.targets().isItemsModifiedBySelector()) {
            ctx.targets().setItems(selectorContext.targets().items());
        }

        if (selectorContext.targets().isUsersModifiedBySelector()) {
            ctx.targets().setUsers(selectorContext.targets().users());
        }

        return ctx.targets();
    }

    /**
     * Set while a stack's selectors are being re-run to answer "what did the selectors pick". A
     * selector whose own reference reads that source would otherwise start the same run again,
     * forever, until the thread's stack overflows.
     */
    private static final ThreadLocal<Boolean> RESOLVING_SELECTORS = new ThreadLocal<>();

    private static WiredContext executeSelectors(WiredContext originalCtx) {
        if (originalCtx == null || RESOLVING_SELECTORS.get() != null) {
            return null;
        }

        RESOLVING_SELECTORS.set(Boolean.TRUE);
        try {
            return runSelectors(originalCtx);
        } finally {
            RESOLVING_SELECTORS.remove();
        }
    }

    private static WiredContext runSelectors(WiredContext originalCtx) {

        Room room = originalCtx.room();
        UserItem triggerItem = originalCtx.triggerItem();

        if (room == null || triggerItem == null || room.getRoomSpecialTypes() == null) {
            return null;
        }

        WiredContext selectorCtx = new WiredContext(
                originalCtx.event(),
                triggerItem,
                originalCtx.stack(),
                originalCtx.services(),
                new WiredState(100),
                originalCtx.legacySettings());
        selectorCtx.setIncludeWiredSelectorItems(originalCtx.includeWiredSelectorItems());

        List<InteractionWiredEffect> selectorEffects = getOrderedSelectorEffects(originalCtx, room, triggerItem);
        WiredTargets.Defaults defaults = selectorCtx.targets().setDefaultsAside();
        try {
            executeSelectorEffects(selectorCtx, selectorEffects, false);
            executeSelectorEffects(selectorCtx, selectorEffects, true);
        } finally {
            selectorCtx.targets().restoreDefaults(defaults);
        }

        applySelectionFilterExtras(room, triggerItem, selectorCtx);

        return selectorCtx;
    }

    private static void executeSelectorEffects(
            WiredContext selectorCtx, List<InteractionWiredEffect> selectorEffects, boolean deferred) {
        for (InteractionWiredEffect effect : selectorEffects) {
            if (effect == null || effect.usesExistingSelectorTargets() != deferred) {
                continue;
            }

            if (effect.requiresActor() && !selectorCtx.hasActor()) {
                continue;
            }

            try {
                selectorCtx.state().step();
                WiredExecutionScope.execute(effect, selectorCtx);
            } catch (Exception ignored) {
                WiredCompatibilityDiagnostics.record(
                        WiredCompatibilityDiagnostics.FailurePoint.SOURCE_SELECTOR_EFFECT,
                        selectorCtx.room().getId(),
                        effect.getId(),
                        ignored);
            }
        }
    }

    private static WiredContext cloneSelectorContext(WiredContext originalCtx, boolean includeWiredItems) {
        if (originalCtx == null) {
            return null;
        }

        WiredContext selectorCtx = new WiredContext(
                originalCtx.event(),
                originalCtx.triggerItem(),
                originalCtx.stack(),
                originalCtx.services(),
                new WiredState(100),
                originalCtx.legacySettings());
        selectorCtx.setIncludeWiredSelectorItems(includeWiredItems);
        return selectorCtx;
    }

    private static List<InteractionWiredEffect> getOrderedSelectorEffects(
            WiredContext originalCtx, Room room, UserItem triggerItem) {
        List<InteractionWiredEffect> selectorEffects = new ArrayList<>();

        if (originalCtx != null && originalCtx.hasStack()) {
            for (IWiredEffect effect : originalCtx.stack().effects()) {
                if (effect instanceof InteractionWiredEffect wiredEffect && effect.isSelector()) {
                    selectorEffects.add(wiredEffect);
                }
            }

            if (!selectorEffects.isEmpty()) {
                return selectorEffects;
            }
        }

        Collection<InteractionWiredEffect> roomEffects =
                room.getRoomSpecialTypes().getEffects(triggerItem.getX(), triggerItem.getY());
        for (InteractionWiredEffect effect : WiredExecutionOrderUtil.sort(roomEffects)) {
            if (effect != null && effect.isSelector()) {
                selectorEffects.add(effect);
            }
        }

        return selectorEffects;
    }

    private static void applySelectionFilterExtras(Room room, UserItem triggerItem, WiredContext selectorCtx) {
        WiredSelectionFilterSupport.applySelectorFilters(room, triggerItem, selectorCtx);
    }

    private static List<UserItem> resolveItemsInternal(
            WiredContext ctx, int sourceType, Collection<UserItem> selectedItems, boolean allowTriggerItemFallback) {
        if (ctx == null) {
            return Collections.emptyList();
        }

        switch (sourceType) {
            case SOURCE_TRIGGER:
                return resolveTriggerItems(ctx, allowTriggerItemFallback);
            case SOURCE_SELECTED:
                return (selectedItems != null) ? new ArrayList<>(selectedItems) : Collections.emptyList();
            case SOURCE_SELECTOR:
                WiredTargets itemTargets = getSelectorTargets(ctx);
                return itemTargets.isItemsModifiedBySelector()
                        ? new ArrayList<>(itemTargets.items())
                        : Collections.emptyList();
            case SOURCE_SIGNAL:
                if (ctx.eventType() == WiredEvent.Type.SIGNAL_RECEIVED) {
                    // Everything the signal passed on. A signal built without the sets still names its one
                    // furni, unless that is the receiving antenna (the triggering furni of the stack).
                    List<UserItem> forwarded = ctx.event().getForwardedItems();
                    if (!forwarded.isEmpty()) {
                        return new ArrayList<>(forwarded);
                    }
                    return ctx.sourceItem()
                            .filter(item -> item.getId() != ctx.event().getSignalChannel())
                            .map(Collections::singletonList)
                            .orElse(Collections.emptyList());
                }
                return Collections.emptyList();
            default:
                return resolveTriggerItems(ctx, allowTriggerItemFallback);
        }
    }

    private static List<RoomUnit> resolveUsersInternal(
            WiredContext ctx, int sourceType, Collection<RoomUnit> selectedUsers) {
        if (ctx == null) {
            return Collections.emptyList();
        }

        switch (sourceType) {
            case SOURCE_TRIGGER:
                return triggeringUsers(ctx);
            case SOURCE_CLICKED_USER:
                // A click on a user-menu row of the wired context menu names the clicked unit too.
                if (ctx.eventType() == WiredEvent.Type.USER_CLICKS_USER
                        || WiredContextMenus.isUnitClickEvent(ctx.event())) {
                    return ctx.event()
                            .getTargetUnit()
                            .map(Collections::singletonList)
                            .orElse(Collections.emptyList());
                }
                return Collections.emptyList();
            case SOURCE_REACHED_USER:
                if (ctx.eventType() == WiredEvent.Type.BOT_REACHED_USER) {
                    return ctx.event()
                            .getTargetUnit()
                            .map(Collections::singletonList)
                            .orElse(Collections.emptyList());
                }
                return Collections.emptyList();
            case SOURCE_SELECTED:
                return (selectedUsers != null) ? new ArrayList<>(selectedUsers) : Collections.emptyList();
            case SOURCE_SELECTOR:
                WiredTargets userTargets = getSelectorTargets(ctx);
                return userTargets.isUsersModifiedBySelector()
                        ? new ArrayList<>(userTargets.users())
                        : Collections.emptyList();
            case SOURCE_SIGNAL:
                if (ctx.eventType() == WiredEvent.Type.SIGNAL_RECEIVED) {
                    List<RoomUnit> forwarded = ctx.event().getForwardedUsers();
                    if (!forwarded.isEmpty()) {
                        return new ArrayList<>(forwarded);
                    }
                    return ctx.actor().map(Collections::singletonList).orElse(Collections.emptyList());
                }
                return Collections.emptyList();
            default:
                return triggeringUsers(ctx);
        }
    }

    /**
     * The triggering user: the event's actor. When a bot reaches a user that is the bot, as in Habbo
     * (a Bot Talk To Avatar to the triggering user says nothing); the user it reached is the Reached
     * User source.
     */
    private static List<RoomUnit> triggeringUsers(WiredContext ctx) {
        return ctx.actor().map(Collections::singletonList).orElse(Collections.emptyList());
    }

    private static List<UserItem> resolveTriggerItems(WiredContext ctx, boolean allowTriggerItemFallback) {
        if (ctx == null) {
            return Collections.emptyList();
        }

        if (ctx.sourceItem().isPresent()) {
            return Collections.singletonList(ctx.sourceItem().get());
        }

        if (allowTriggerItemFallback && ctx.triggerItem() != null) {
            return Collections.singletonList(ctx.triggerItem());
        }

        return Collections.emptyList();
    }
}
