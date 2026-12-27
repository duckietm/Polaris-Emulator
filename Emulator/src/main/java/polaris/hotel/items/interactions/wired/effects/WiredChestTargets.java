package polaris.hotel.items.interactions.wired.effects;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import polaris.hotel.items.interactions.InteractionWiredEffect;
import polaris.hotel.items.interactions.wired.chest.ChestTransactionFailures;
import polaris.hotel.items.interactions.wired.chest.InteractionWiredChest;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wired.core.WiredValueVariable;
import polaris.hotel.wired.core.WiredVariableOperand;
import polaris.messages.incoming.wired.WiredSaveException;
import polaris.messages.outgoing.generic.alerts.BubbleAlertComposer;

/**
 * Which chests the two give-from-chest boxes reach, shared by both.
 *
 * <p>Official rules: a save may only pick upgraded (wired) chests of the box's kind, and is refused
 * with the box's key otherwise; at run time only an upgraded, unlocked chest is used, and when there
 * is none the triggering user is told so with transaction failure 15.
 */
final class WiredChestTargets {
    static final String REQUIRE_COIN_CHESTS = "wiredfurni.error.require_coin_chests";
    static final String REQUIRE_FURNI_CHESTS = "wiredfurni.error.require_furni_chests";

    /** The official furni slots: the chests (picked by default) and the variable holder slot. */
    static final int DEFAULT_CHEST_SOURCE = WiredSourceUtil.SOURCE_SELECTED;

    static final int DEFAULT_SECOND_FURNI_SOURCE = WiredSourceUtil.SOURCE_SELECTOR;
    static final int DEFAULT_SECOND_USER_SOURCE = WiredSourceUtil.SOURCE_SELECTOR;

    private WiredChestTargets() {}

    /**
     * Refuse a save whose picks are not all upgraded chests of {@code kind}. Runs before the box
     * changes anything, so a refused save leaves the box as it was.
     */
    static void validatePicks(
            Room room, int[] furniIds, Class<? extends InteractionWiredChest> kind, String refusalKey, int ownerId)
            throws WiredSaveException {
        if (furniIds == null || furniIds.length == 0) return;
        if (room == null) throw new WiredSaveException("Room not found");

        for (int id : furniIds) {
            UserItem item = room.getUserItem(id);
            // A pick the room no longer holds is dropped at run time like any stale pick.
            if (item == null) continue;
            if (!kind.isInstance(item)
                    || !((InteractionWiredChest) item).answersWired()
                    || item.getUserId() != ownerId) {
                throw new WiredSaveException(refusalKey);
            }
        }
    }

    /** The picked chests that are still in the room. */
    static List<UserItem> picked(Room room, Collection<Integer> chestIds) {
        List<UserItem> items = new ArrayList<>();
        if (room == null) return items;
        for (Integer id : chestIds) {
            UserItem item = room.getUserItem(id);
            if (item != null) items.add(item);
        }
        return items;
    }

    /**
     * The first chest of {@code kind} that wired may take from: upgraded, not locked, and the box owner's own. Any
     * chest in the room used to do, so a box handed out what other users had put in theirs.
     */
    static <T extends InteractionWiredChest> T firstUsable(
            Collection<UserItem> candidates, Class<T> kind, int ownerId) {
        for (UserItem item : candidates) {
            if (!kind.isInstance(item)) continue;
            T chest = kind.cast(item);
            if (usable(chest, ownerId)) return chest;
        }
        return null;
    }

    /** Every chest of {@code kind} that wired may take from, in source order. */
    static <T extends InteractionWiredChest> List<T> allUsable(
            Collection<UserItem> candidates, Class<T> kind, int ownerId) {
        List<T> usable = new ArrayList<>();
        for (UserItem item : candidates) {
            if (!kind.isInstance(item)) continue;
            T chest = kind.cast(item);
            if (usable(chest, ownerId) && !usable.contains(chest)) usable.add(chest);
        }
        return usable;
    }

    private static boolean usable(InteractionWiredChest chest, int ownerId) {
        return chest.answersWired() && !chest.getContents().isLocked() && chest.getUserId() == ownerId;
    }

    /** Resolve the box's chest source to every chest it may take from this time (AIR: all of them). */
    static <T extends InteractionWiredChest> List<T> resolveAll(
            WiredContext ctx, Room room, int chestSource, Collection<Integer> chestIds, Class<T> kind, int ownerId) {
        return allUsable(WiredSourceUtil.resolveItems(ctx, chestSource, picked(room, chestIds)), kind, ownerId);
    }

    /** Resolve the box's chest source and pick the chest it uses this time. */
    static <T extends InteractionWiredChest> T resolve(
            WiredContext ctx, Room room, int chestSource, Collection<Integer> chestIds, Class<T> kind, int ownerId) {
        List<UserItem> candidates = WiredSourceUtil.resolveItems(ctx, chestSource, picked(room, chestIds));
        return firstUsable(candidates, kind, ownerId);
    }

    /** No usable chest: the triggering user hears why, as the official hotel answers it. */
    static void answerNoUsableChest(WiredContext ctx, Room room) {
        if (ctx == null || room == null) return;
        ctx.actor().ifPresent(unit -> {
            User user = room.getUser(unit);
            ChestTransactionFailures.send(user, ChestTransactionFailures.NO_OR_LOCKED_CHESTS);
        });

        // AIR also shows the whole room its transaction failure dialog, at most once every 20 s.
        if (room.getWiredRuntime() != null
                && room.getWiredRuntime().tryTransactionFailureDialog(System.currentTimeMillis())) {
            Map<String, String> keys = new HashMap<>();
            keys.put("image", "${image.library.url}album1584/WIRD2.png");
            keys.put("message", "${room.error.wired.transaction_failure}");
            room.sendComposer(new BubbleAlertComposer("wired.error", keys).compose());
        }
    }

    /**
     * A box set to give everything resolved several users: nothing is given (it cannot be split), the triggering user
     * hears why (16) and the monitor counts it, since it is the box's setup.
     */
    static void answerCannotGiveAllToMany(WiredContext ctx, Room room, String sourceLabel, int boxId) {
        if (ctx == null || room == null) return;
        ctx.actor()
                .ifPresent(unit -> ChestTransactionFailures.send(
                        room.getUser(unit), ChestTransactionFailures.CANNOT_GIVE_ALL_TO_MANY));
        ChestTransactionFailures.noteOnMonitor(
                room, ChestTransactionFailures.CANNOT_GIVE_ALL_TO_MANY, sourceLabel, boxId);
    }

    /**
     * Whose variable an amount or a multiplier is read on (AIR {@code variables_reference}): a furni source for a furni
     * variable, a user source for a user variable. The first picks are source 100, the second source 101.
     */
    record VariableReference(
            int furniSource, Collection<Integer> firstPicks, Collection<Integer> secondPicks, int userSource) {
        Integer read(WiredContext ctx, Room room, int target, int variableId) {
            boolean second = this.furniSource == WiredVariableOperand.SOURCE_SECONDARY_SELECTED;
            return WiredValueVariable.read(
                    ctx,
                    room,
                    target,
                    variableId,
                    second ? WiredSourceUtil.SOURCE_SELECTED : this.furniSource,
                    picked(room, second ? this.secondPicks : this.firstPicks),
                    this.userSource);
        }
    }

    /**
     * What a give-from-chest box tells the room's transaction triggers about one give, with the box as the triggering
     * furni; null when it stays silent. A box that itself runs from a transaction trigger is silent: its own event would
     * start that stack again until the chests are empty.
     */
    static WiredEvent transactionEvent(
            InteractionWiredEffect box,
            WiredContext ctx,
            Room room,
            RoomUnit actor,
            int failure,
            WiredEvent.TransactionTotals totals) {
        WiredEvent.Type running = ctx.eventType();
        if (running == WiredEvent.Type.TRANSACTION_COMPLETE || running == WiredEvent.Type.TRANSACTION_FAIL) return null;

        WiredEvent.Builder builder = WiredEvent.builder(
                        failure == ChestTransactionFailures.NONE
                                ? WiredEvent.Type.TRANSACTION_COMPLETE
                                : WiredEvent.Type.TRANSACTION_FAIL,
                        room)
                .sourceItem(box)
                .transactionFailureReason(failure)
                .transactionTotals(totals);
        RoomTile tile = room.getLayout() == null ? null : room.getLayout().getTile(box.getX(), box.getY());
        if (tile != null) builder.tile(tile);
        if (actor != null) builder.actor(actor);
        return builder.build();
    }

    /** An official furni source a chest slot may hold; anything else falls back to the default. */
    static int normalizeChestSource(int source) {
        return switch (source) {
            case WiredSourceUtil.SOURCE_TRIGGER,
                    WiredSourceUtil.SOURCE_SELECTED,
                    WiredVariableOperand.SOURCE_SECONDARY_SELECTED,
                    WiredSourceUtil.SOURCE_SELECTOR,
                    WiredSourceUtil.SOURCE_SIGNAL -> source;
            default -> DEFAULT_CHEST_SOURCE;
        };
    }
}
