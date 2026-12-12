package polaris.hotel.wired.core;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import polaris.hotel.items.FurnitureDirections;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionStackHelper;
import polaris.hotel.items.interactions.InteractionStackWalkHelper;
import polaris.hotel.items.interactions.InteractionWiredExtra;
import polaris.hotel.items.interactions.wired.extra.WiredExtraAnimationTime;
import polaris.hotel.items.interactions.wired.extra.WiredExtraMoveCarryUsers;
import polaris.hotel.items.interactions.wired.extra.WiredExtraMoveNoAnimation;
import polaris.hotel.items.interactions.wired.extra.WiredExtraMovePhysics;
import polaris.hotel.items.interactions.wired.extra.WiredExtraMovementCurve;
import polaris.hotel.items.interactions.wired.extra.WiredExtraProjectile;
import polaris.hotel.rooms.FurnitureMovementError;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomFurniHeightLimit;
import polaris.hotel.rooms.RoomLayout;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitStatus;
import polaris.hotel.rooms.RoomUnitType;
import polaris.hotel.rooms.WiredBoxFlashes;
import polaris.hotel.rooms.WiredFurniStateBatch;
import polaris.hotel.rooms.WiredProjectileFlights;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.rooms.WiredMovementsComposer;
import polaris.messages.outgoing.rooms.items.FloorItemOnRollerComposer;
import polaris.messages.outgoing.rooms.items.FloorItemUpdateComposer;
import polaris.messages.outgoing.rooms.users.RoomUserStatusComposer;

public final class WiredMoveCarryHelper {
    private static final double DIRECT_HEIGHT_TOLERANCE = 0.1D;
    /** A rider is drawn one unit above the pet he rides. */
    private static final double RIDER_HEIGHT = 1.0D;
    /** How close a furni's bottom is to the top under it to count as resting on it. */
    private static final double STACK_TOLERANCE = 0.01D;

    private static final int STATUS_SUPPRESSION_GRACE_MS = 250;
    private static final long USER_FOLLOWER_TTL_MS = 10000L;
    private static final ThreadLocal<Set<Integer>> SUPPRESSED_STATUS_ROOM_UNIT_IDS = new ThreadLocal<>();
    private static final ThreadLocal<List<WiredMovementsComposer.MovementData>> COLLECTED_MOVEMENTS =
            new ThreadLocal<>();
    private static final ThreadLocal<Integer> MOVEMENT_COLLECTION_DEPTH = new ThreadLocal<>();
    // The furni a firing moved without animation, in the order first moved: each gets one object update with its
    // final tile, rotation and height when the firing ends, instead of one per move.
    private static final ThreadLocal<Map<Integer, MovedFurni>> PENDING_OBJECT_UPDATES = new ThreadLocal<>();

    private record MovedFurni(Room room, UserItem item) {}
    // The firings that opened the nested collections, innermost last. A firing that does not run
    // Execute in Order sends nothing for a furni it moves and brings back, as in Habbo.
    private static final ThreadLocal<Deque<Firing>> FIRINGS = ThreadLocal.withInitial(ArrayDeque::new);
    private static final ThreadLocal<int[]> FIRING_COUNTER = ThreadLocal.withInitial(() -> new int[1]);
    // Per furni in the collection: the one firing that moved it, or MANY_FIRINGS.
    private static final ThreadLocal<Map<Integer, Integer>> FURNI_FIRINGS = ThreadLocal.withInitial(HashMap::new);
    private static final ThreadLocal<Map<Integer, Integer>> ORIGINAL_ROTATIONS = ThreadLocal.withInitial(HashMap::new);
    private static final int MANY_FIRINGS = -1;

    private record Firing(int id, boolean dropsReturnedFurni) {}

    // Keyed by the unit itself: a unit id is only unique inside its room, so two rooms would share an integer key.
    // The hold also keeps the posture the clients last got, so a sit or lay that starts during a ride still goes out.
    private record StatusHold(long until, String posture) {}

    private static final Map<RoomUnit, StatusHold> SUPPRESSED_STATUS_COMPOSER_UNTIL =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<RoomUnit, ConcurrentHashMap<Integer, UserFollowEntry>> ACTIVE_USER_FOLLOWERS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private WiredMoveCarryHelper() {}

    public static FurnitureMovementError getMovementError(
            Room room, UserItem stackItem, UserItem movingItem, RoomTile targetTile, int rotation, WiredContext ctx) {
        if (room == null || movingItem == null || targetTile == null) {
            return FurnitureMovementError.INVALID_MOVE;
        }

        if (!hasMovementBehaviorExtra(room, stackItem)) {
            return room.furnitureFitsAt(targetTile, movingItem, rotation, true);
        }

        CarryContext carryContext = prepareCarryContext(room, stackItem, movingItem, ctx);
        WiredMovementPhysics movementPhysics = getMovementPhysics(room, stackItem, movingItem, ctx);
        FurnitureMovementError movementError =
                room.furnitureFitsAtWithPhysics(targetTile, movingItem, rotation, false, movementPhysics);

        if (movementError != FurnitureMovementError.NONE) {
            return movementError;
        }

        if (!carryContext.active) {
            return room.furnitureFitsAtWithPhysics(targetTile, movingItem, rotation, true, movementPhysics);
        }

        return getBlockingUnitError(room, movingItem, targetTile, rotation, carryContext, movementPhysics);
    }

    public static FurnitureMovementError moveFurni(
            Room room,
            UserItem stackItem,
            UserItem movingItem,
            RoomTile targetTile,
            int rotation,
            User actor,
            boolean sendUpdates,
            WiredContext ctx) {
        return moveFurni(
                room,
                stackItem,
                movingItem,
                targetTile,
                rotation,
                null,
                actor,
                sendUpdates,
                ctx,
                null,
                null,
                WiredMovementsComposer.FURNI_ANCHOR_NONE,
                0);
    }

    public static FurnitureMovementError moveFurni(
            Room room,
            UserItem stackItem,
            UserItem movingItem,
            RoomTile targetTile,
            int rotation,
            Double z,
            User actor,
            boolean sendUpdates,
            WiredContext ctx) {
        return moveFurni(
                room,
                stackItem,
                movingItem,
                targetTile,
                rotation,
                z,
                actor,
                sendUpdates,
                ctx,
                null,
                null,
                WiredMovementsComposer.FURNI_ANCHOR_NONE,
                0);
    }

    public static FurnitureMovementError moveFurni(
            Room room,
            UserItem stackItem,
            UserItem movingItem,
            RoomTile targetTile,
            int rotation,
            Double z,
            User actor,
            boolean sendUpdates,
            WiredContext ctx,
            Integer animationDurationOverride) {
        return moveFurni(
                room,
                stackItem,
                movingItem,
                targetTile,
                rotation,
                z,
                actor,
                sendUpdates,
                ctx,
                animationDurationOverride,
                null,
                WiredMovementsComposer.FURNI_ANCHOR_NONE,
                0);
    }

    public static FurnitureMovementError moveFurni(
            Room room,
            UserItem stackItem,
            UserItem movingItem,
            RoomTile targetTile,
            int rotation,
            Double z,
            User actor,
            boolean sendUpdates,
            WiredContext ctx,
            Integer animationDurationOverride,
            Integer animationElapsedOverride) {
        return moveFurni(
                room,
                stackItem,
                movingItem,
                targetTile,
                rotation,
                z,
                actor,
                sendUpdates,
                ctx,
                animationDurationOverride,
                animationElapsedOverride,
                WiredMovementsComposer.FURNI_ANCHOR_NONE,
                0);
    }

    public static FurnitureMovementError moveFurni(
            Room room,
            UserItem stackItem,
            UserItem movingItem,
            RoomTile targetTile,
            int rotation,
            Double z,
            User actor,
            boolean sendUpdates,
            WiredContext ctx,
            Integer animationDurationOverride,
            Integer animationElapsedOverride,
            int anchorType,
            int anchorId) {
        if (room == null || movingItem == null || targetTile == null) {
            return FurnitureMovementError.INVALID_MOVE;
        }

        if (isCollectingMovements()) {
            ORIGINAL_ROTATIONS.get().putIfAbsent(movingItem.getId(), movingItem.getRotation());
        }

        rotation = resolveProjectileRotation(room, stackItem, movingItem, targetTile, rotation);

        if (!hasMovementBehaviorExtra(room, stackItem)) {
            return moveFurniLegacy(room, movingItem, targetTile, rotation, z, actor, sendUpdates);
        }

        RoomTile oldLocation =
                room.getLayout() == null ? null : room.getLayout().getTile(movingItem.getX(), movingItem.getY());
        double oldZ = movingItem.getZ();
        CarryContext carryContext = prepareCarryContext(room, stackItem, movingItem, ctx);

        // A furni that stays on its tile (an altitude or rotation write) takes the users sitting or lying on it along,
        // in the same animation: otherwise the tile update moved them to the new height at once while the furni was
        // still animating there, and a repeating move left them bouncing out of step with their seat.
        // The same goes for the users standing on it: a furni that wired raises or lowers lifts everyone it holds up
        // in its own movement, so they glide with it instead of snapping to the new height.
        // Raised or lowered without a turn, the furni stacked on it goes along by the same height, at the same speed.
        List<UserItem> stacked = (z != null
                        && isSameTile(oldLocation, targetTile)
                        && rotation % 8 == movingItem.getRotation()
                        && Double.compare(z, oldZ) != 0)
                ? stackedOn(movingItem, room.getFloorItems())
                : List.of();
        if (!carryContext.active && isSameTile(oldLocation, targetTile)) {
            carryContext = prepareInPlaceCarryContext(room, movingItem, stacked);
        }

        // A furni that stays on its own tiles cannot land on anyone: wired may raise, lower or turn it while users
        // stand on it. Only a turn that reaches a new tile is checked for users, as a move is.
        boolean inPlace = isSameTile(oldLocation, targetTile) && keepsFootprint(room, movingItem, targetTile, rotation);
        WiredMovementPhysics movementPhysics = getMovementPhysics(room, stackItem, movingItem, ctx);
        FurnitureMovementError movementError =
                room.furnitureFitsAtWithPhysics(targetTile, movingItem, rotation, false, movementPhysics);

        if (movementError != FurnitureMovementError.NONE) {
            return movementError;
        }

        if (inPlace) {
            movementError = FurnitureMovementError.NONE;
        } else if (carryContext.active) {
            movementError = getBlockingUnitError(room, movingItem, targetTile, rotation, carryContext, movementPhysics);
        } else {
            movementError = room.furnitureFitsAtWithPhysics(targetTile, movingItem, rotation, true, movementPhysics);
        }

        if (movementError != FurnitureMovementError.NONE) {
            return movementError;
        }

        boolean useWiredMovements = !hasNoAnimationExtra(room, stackItem);
        int animationDuration = animationDurationOverride != null
                ? Math.max(50, animationDurationOverride)
                : getAnimationDuration(room, stackItem, WiredMovementsComposer.DEFAULT_DURATION);
        Set<Integer> previousSuppressedRoomUnitIds = SUPPRESSED_STATUS_ROOM_UNIT_IDS.get();

        if (carryContext.active) {
            HashSet<Integer> suppressedRoomUnitIds = previousSuppressedRoomUnitIds == null
                    ? new HashSet<>()
                    : new HashSet<>(previousSuppressedRoomUnitIds);
            suppressedRoomUnitIds.addAll(carryContext.carriedUserIds);
            SUPPRESSED_STATUS_ROOM_UNIT_IDS.set(suppressedRoomUnitIds);
        }

        FurnitureMovementError result;
        Double targetZ = z;

        if (targetZ == null && movementPhysics.isKeepAltitude()) {
            targetZ = oldZ;
        }

        try {
            result = (targetZ == null)
                    ? room.moveFurniToWithPhysics(
                            movingItem, targetTile, rotation, actor, !useWiredMovements, false, movementPhysics)
                    : room.moveFurniToWithPhysics(
                            movingItem,
                            targetTile,
                            rotation,
                            targetZ,
                            actor,
                            !useWiredMovements,
                            false,
                            movementPhysics);
        } finally {
            if (carryContext.active) {
                if (previousSuppressedRoomUnitIds == null || previousSuppressedRoomUnitIds.isEmpty()) {
                    SUPPRESSED_STATUS_ROOM_UNIT_IDS.remove();
                } else {
                    SUPPRESSED_STATUS_ROOM_UNIT_IDS.set(previousSuppressedRoomUnitIds);
                }
            }
        }

        List<WiredMovementsComposer.MovementData> stackMovements = new ArrayList<>();
        if (result == FurnitureMovementError.NONE && !stacked.isEmpty()) {
            moveStack(room, stacked, movingItem.getZ() - oldZ, stackMovements, animationDuration, useWiredMovements);
        }

        if (result == FurnitureMovementError.NONE) {
            if (!useWiredMovements) {
                applyInstantCarryState(room, movingItem, targetTile, rotation, carryContext);
            } else if (oldLocation != null) {
                WiredExtraProjectile projectile = getProjectile(room, stackItem, movingItem);
                int dx = targetTile.x - oldLocation.x;
                int dy = targetTile.y - oldLocation.y;
                int overshoot = 0;

                if (projectile != null) {
                    if (animationDurationOverride == null) {
                        animationDuration = projectile.resolveDuration(
                                ctx, room, dx, dy, movingItem.getZ() - oldZ, animationDuration);
                    }
                    overshoot = projectile.resolveOvershoot(ctx, room, dx, dy);
                }

                room.getWiredRuntime().markFurnitureMoving(movingItem, animationDuration);
                int jumpStrength = sendMoveStyleHint(room, stackItem, movingItem, ctx, projectile, overshoot);

                if (projectile != null) {
                    launchProjectile(room, movingItem, oldLocation, oldZ, animationDuration, projectile);
                    // A furni with a single direction cannot turn and leaves the shooter as is, as in Habbo.
                    if (FurnitureDirections.of(movingItem).count() != 1) {
                        projectile.aimShooter(room, ctx, dx, dy);
                    }
                }

                sendAnimatedMove(
                        room,
                        movingItem,
                        oldLocation,
                        oldZ,
                        targetTile,
                        rotation,
                        carryContext,
                        animationDuration,
                        (animationElapsedOverride != null) ? Math.max(0, animationElapsedOverride) : 0,
                        anchorType,
                        anchorId,
                        jumpStrength,
                        stackMovements);
            }
        }

        return result;
    }

    private static FurnitureMovementError moveFurniLegacy(
            Room room,
            UserItem movingItem,
            RoomTile targetTile,
            int rotation,
            Double z,
            User actor,
            boolean sendUpdates) {
        if (room == null || movingItem == null || targetTile == null) {
            return FurnitureMovementError.INVALID_MOVE;
        }

        RoomTile oldLocation =
                room.getLayout() == null ? null : room.getLayout().getTile(movingItem.getX(), movingItem.getY());
        double oldZ = movingItem.getZ();

        // A turn on the furni's own tiles is not stopped by the users standing on it, as an altitude write never was.
        boolean inPlace = isSameTile(oldLocation, targetTile) && keepsFootprint(room, movingItem, targetTile, rotation);

        // A stack without a movement extra lifts as well: a furni raised or lowered on its own tiles takes everyone
        // it holds up along in its movement, instead of leaving them to snap to the new height with the tile update.
        // Raised or lowered without a turn, the furni stacked on it goes along by the same height.
        List<UserItem> stacked = (!sendUpdates
                        && inPlace
                        && z != null
                        && rotation % 8 == movingItem.getRotation()
                        && Double.compare(z, oldZ) != 0)
                ? stackedOn(movingItem, room.getFloorItems())
                : List.of();
        CarryContext lift = (!sendUpdates && inPlace && z != null)
                ? prepareInPlaceCarryContext(room, movingItem, stacked)
                : CarryContext.disabled();
        List<WiredMovementsComposer.MovementData> stackMovements = new ArrayList<>();
        Set<Integer> previousSuppressedRoomUnitIds = SUPPRESSED_STATUS_ROOM_UNIT_IDS.get();

        if (lift.active) {
            HashSet<Integer> suppressedRoomUnitIds = previousSuppressedRoomUnitIds == null
                    ? new HashSet<>()
                    : new HashSet<>(previousSuppressedRoomUnitIds);
            suppressedRoomUnitIds.addAll(lift.carriedUserIds);
            SUPPRESSED_STATUS_ROOM_UNIT_IDS.set(suppressedRoomUnitIds);
        }

        FurnitureMovementError result;
        try {
            if (z != null) {
                result = room.moveFurniTo(movingItem, targetTile, rotation, z, actor, sendUpdates, false);
                if (result == FurnitureMovementError.NONE && !stacked.isEmpty()) {
                    moveStack(
                            room,
                            stacked,
                            movingItem.getZ() - oldZ,
                            stackMovements,
                            WiredMovementsComposer.DEFAULT_DURATION,
                            true);
                }
            } else if (inPlace) {
                result = room.moveFurniTo(movingItem, targetTile, rotation, actor, sendUpdates, false);
            } else {
                result = room.moveFurniTo(movingItem, targetTile, rotation, actor, sendUpdates);
            }
        } finally {
            if (lift.active) {
                if (previousSuppressedRoomUnitIds == null || previousSuppressedRoomUnitIds.isEmpty()) {
                    SUPPRESSED_STATUS_ROOM_UNIT_IDS.remove();
                } else {
                    SUPPRESSED_STATUS_ROOM_UNIT_IDS.set(previousSuppressedRoomUnitIds);
                }
            }
        }

        List<CarriedUnitMove> liftedMoves = (lift.active && result == FurnitureMovementError.NONE)
                ? getCarriedUnitMoves(room, movingItem, targetTile, rotation, lift)
                : List.of();

        if (result == FurnitureMovementError.NONE
                && !sendUpdates
                && oldLocation != null
                && (oldLocation.x != targetTile.x
                        || oldLocation.y != targetTile.y
                        || Double.compare(oldZ, movingItem.getZ()) != 0)) {
            room.getWiredRuntime().markFurnitureMoving(movingItem, WiredMovementsComposer.DEFAULT_DURATION);
            List<WiredMovementsComposer.MovementData> collectedMovements = COLLECTED_MOVEMENTS.get();
            List<WiredMovementsComposer.MovementData> movements = new ArrayList<>();
            movements.add(WiredMovementsComposer.furniMovement(
                    movingItem.getId(),
                    oldLocation.x,
                    oldLocation.y,
                    targetTile.x,
                    targetTile.y,
                    oldZ,
                    movingItem.getZ(),
                    movingItem.getRotation(),
                    WiredMovementsComposer.DEFAULT_DURATION,
                    0,
                    WiredMovementsComposer.FURNI_ANCHOR_NONE,
                    0));

            movements.addAll(stackMovements);
            for (CarriedUnitMove liftedMove : liftedMoves) {
                movements.add(carriedUnitMovement(liftedMove, WiredMovementsComposer.DEFAULT_DURATION));
            }

            if (collectedMovements != null) {
                for (WiredMovementsComposer.MovementData movement : movements) {
                    collect(collectedMovements, movement);
                }
            } else if (liftedMoves.isEmpty() && stackMovements.isEmpty()) {
                room.sendComposer(new FloorItemOnRollerComposer(
                                movingItem, null, oldLocation, oldZ, targetTile, movingItem.getZ(), 0, room)
                        .compose());
            } else {
                room.sendComposer(new WiredMovementsComposer(movements).compose());
            }

            for (CarriedUnitMove liftedMove : liftedMoves) {
                updateCarriedUnitState(liftedMove);
            }
        }

        return result;
    }

    public static boolean shouldSuppressStatusUpdate(RoomUnit roomUnit) {
        if (roomUnit == null) {
            return false;
        }

        Set<Integer> suppressedRoomUnitIds = SUPPRESSED_STATUS_ROOM_UNIT_IDS.get();
        return suppressedRoomUnitIds != null && suppressedRoomUnitIds.contains(roomUnit.getId());
    }

    public static boolean shouldSuppressStatusComposer(RoomUnit roomUnit) {
        if (roomUnit == null) {
            return false;
        }

        StatusHold suppressedUntil = SUPPRESSED_STATUS_COMPOSER_UNTIL.get(roomUnit);

        if (suppressedUntil == null) {
            return false;
        }

        // A posture change (a rider that sits down or stands up on its ride) is never held back: the status carries it,
        // and the clients keep the ride's slide for the location. The next ride tick starts a new hold.
        if (!suppressedUntil.posture().equals(posture(roomUnit))) {
            SUPPRESSED_STATUS_COMPOSER_UNTIL.remove(roomUnit, suppressedUntil);
            return false;
        }

        // A unit that walks off has left its ride: its walk, and the sit at the end of it, go out at once instead of
        // waiting for the ride's hold to run out (a seat moved after it would otherwise never announce the sit).
        if (roomUnit.isWalking()) {
            SUPPRESSED_STATUS_COMPOSER_UNTIL.remove(roomUnit, suppressedUntil);
            return false;
        }

        if (suppressedUntil.until() <= System.currentTimeMillis()) {
            SUPPRESSED_STATUS_COMPOSER_UNTIL.remove(roomUnit, suppressedUntil);
            return false;
        }

        return true;
    }

    public static void clearStatusComposerSuppression(RoomUnit roomUnit) {
        if (roomUnit == null) {
            return;
        }

        SUPPRESSED_STATUS_COMPOSER_UNTIL.remove(roomUnit);
    }

    public static void beginMovementCollection() {
        beginMovementCollection(false);
    }

    /**
     * Opens a movement collection for one firing.
     *
     * @param dropsReturnedFurni the firing runs its actions without Execute in Order: a furni that
     *     only it moves and that ends where it started gets no entry at all
     */
    public static void beginMovementCollection(boolean dropsReturnedFurni) {
        FIRINGS.get().addLast(new Firing(++FIRING_COUNTER.get()[0], dropsReturnedFurni));
        WiredFurniStateBatch.open();

        Integer currentDepth = MOVEMENT_COLLECTION_DEPTH.get();

        if (currentDepth == null || currentDepth <= 0) {
            COLLECTED_MOVEMENTS.set(new ArrayList<>());
            PENDING_OBJECT_UPDATES.set(new LinkedHashMap<>());
            MOVEMENT_COLLECTION_DEPTH.set(1);
            WiredMoveStyleHelper.beginCollection();
            return;
        }

        MOVEMENT_COLLECTION_DEPTH.set(currentDepth + 1);
    }

    public static ServerMessage finishMovementCollection() {
        FIRINGS.get().pollLast();
        // The firing's furni states go out before its movements; nested firings only close their level.
        WiredFurniStateBatch.close();

        Integer currentDepth = MOVEMENT_COLLECTION_DEPTH.get();

        if (currentDepth != null && currentDepth > 1) {
            MOVEMENT_COLLECTION_DEPTH.set(currentDepth - 1);
            return null;
        }

        List<WiredMovementsComposer.MovementData> movements = COLLECTED_MOVEMENTS.get();
        COLLECTED_MOVEMENTS.remove();
        MOVEMENT_COLLECTION_DEPTH.remove();
        sendPendingObjectUpdates();
        Map<Integer, Integer> furniFirings = new HashMap<>(FURNI_FIRINGS.get());
        Map<Integer, Integer> originalRotations = new HashMap<>(ORIGINAL_ROTATIONS.get());
        FURNI_FIRINGS.get().clear();
        ORIGINAL_ROTATIONS.get().clear();
        // The style hints go out first: the client must know the style before the movement starts.
        WiredMoveStyleHelper.finishCollection();

        Set<Integer> droppable = new HashSet<>();
        for (Map.Entry<Integer, Integer> entry : furniFirings.entrySet()) {
            if (entry.getValue() != MANY_FIRINGS) {
                droppable.add(entry.getKey());
            }
        }
        movements = WiredMovementsComposer.withoutReturnedFurni(movements, droppable, originalRotations);

        if (movements == null || movements.isEmpty()) {
            return null;
        }

        return new WiredMovementsComposer(furniFirst(movements)).compose();
    }

    /**
     * The order one WiredMovements lists a tick's moves in: the furni, then the users, then the turns, each kept in
     * the order it was collected (observed on AIR WIN63-202610201032).
     */
    static List<WiredMovementsComposer.MovementData> furniFirst(List<WiredMovementsComposer.MovementData> movements) {
        List<WiredMovementsComposer.MovementData> ordered = new ArrayList<>(movements.size());
        for (int rank = 0; rank < 3; rank++) {
            for (WiredMovementsComposer.MovementData movement : movements) {
                if (orderRank(movement) == rank) {
                    ordered.add(movement);
                }
            }
        }
        return ordered;
    }

    private static int orderRank(WiredMovementsComposer.MovementData movement) {
        return switch (movement.getType()) {
            case WiredMovementsComposer.TYPE_USER_MOVE -> 1;
            case WiredMovementsComposer.TYPE_USER_DIRECTION -> 2;
            default -> 0;
        };
    }

    /**
     * Adds user moves to the open collection, so they go out in the firing's one WiredMovements.
     *
     * @return false when no collection is open; the caller then sends them itself
     */
    public static boolean collectIfOpen(List<WiredMovementsComposer.MovementData> movements) {
        List<WiredMovementsComposer.MovementData> collected = COLLECTED_MOVEMENTS.get();
        if (collected == null) {
            return false;
        }
        for (WiredMovementsComposer.MovementData movement : movements) {
            collect(collected, movement);
        }
        return true;
    }

    /** Adds a movement to the collection, remembering which firing moved the furni. */
    private static void collect(
            List<WiredMovementsComposer.MovementData> collected, WiredMovementsComposer.MovementData movement) {
        collected.add(movement);

        int furniId = WiredMovementsComposer.furniId(movement);
        if (furniId < 0) {
            return;
        }

        Firing firing = FIRINGS.get().peekLast();
        int firingId = (firing != null && firing.dropsReturnedFurni()) ? firing.id() : MANY_FIRINGS;
        // A furni moved by several firings (a chain of signals) keeps its entries.
        FURNI_FIRINGS
                .get()
                .merge(furniId, firingId, (previous, current) -> previous.equals(current) ? previous : MANY_FIRINGS);
    }

    /** How many movements the open collection holds, or -1 when no collection is open. */
    public static int collectedMovementCount() {
        List<WiredMovementsComposer.MovementData> collected = COLLECTED_MOVEMENTS.get();
        return (collected == null) ? -1 : collected.size();
    }

    /**
     * Lists the furni movements collected since {@code fromIndex} in the given furni order, in the
     * slots they already hold; every other entry keeps its place.
     */
    public static void orderCollectedFurni(int fromIndex, List<Integer> furniOrder) {
        List<WiredMovementsComposer.MovementData> collected = COLLECTED_MOVEMENTS.get();
        if (collected == null || furniOrder == null || fromIndex < 0 || fromIndex >= collected.size()) {
            return;
        }

        Map<Integer, Integer> rank = new HashMap<>();
        for (Integer id : furniOrder) {
            if (id != null) rank.putIfAbsent(id, rank.size());
        }

        List<Integer> slots = new ArrayList<>();
        List<WiredMovementsComposer.MovementData> entries = new ArrayList<>();
        for (int index = fromIndex; index < collected.size(); index++) {
            WiredMovementsComposer.MovementData movement = collected.get(index);
            if (rank.containsKey(WiredMovementsComposer.furniId(movement))) {
                slots.add(index);
                entries.add(movement);
            }
        }

        entries.sort(Comparator.comparingInt(movement -> rank.get(WiredMovementsComposer.furniId(movement))));
        for (int i = 0; i < slots.size(); i++) {
            collected.set(slots.get(i), entries.get(i));
        }
    }

    /**
     * Holds the object update of a furni moved inside a firing until the firing ends, so several moves of one furni
     * go out as one update with where it ended up. False outside a firing: the caller sends the update itself.
     */
    public static boolean deferObjectUpdate(Room room, UserItem item) {
        Map<Integer, MovedFurni> pending = PENDING_OBJECT_UPDATES.get();

        if (pending == null || room == null || item == null) {
            return false;
        }

        pending.putIfAbsent(item.getId(), new MovedFurni(room, item));
        return true;
    }

    /** One update per moved furni, with its state as the firing left it; a furni that left the room gets none. */
    private static void sendPendingObjectUpdates() {
        Map<Integer, MovedFurni> pending = PENDING_OBJECT_UPDATES.get();
        PENDING_OBJECT_UPDATES.remove();

        if (pending == null) {
            return;
        }

        for (MovedFurni moved : pending.values()) {
            if (moved.item().getRoomId() == moved.room().getId()) {
                moved.room().sendComposer(new FloorItemUpdateComposer(moved.item()).compose());
            }
        }
    }

    static boolean isCollectingMovements() {
        Integer depth = MOVEMENT_COLLECTION_DEPTH.get();
        return depth != null && depth > 0;
    }

    static void clearThreadLocalsForCurrentThread() {
        SUPPRESSED_STATUS_ROOM_UNIT_IDS.remove();
        COLLECTED_MOVEMENTS.remove();
        PENDING_OBJECT_UPDATES.remove();
        MOVEMENT_COLLECTION_DEPTH.remove();
        FIRINGS.remove();
        FURNI_FIRINGS.remove();
        ORIGINAL_ROTATIONS.remove();
        WiredMoveStyleHelper.discardCollection();
        WiredFurniStateBatch.clearForCurrentThread();
        WiredBoxFlashes.clearForCurrentThread();
    }

    public static void registerUserFollower(
            Room room,
            UserItem stackItem,
            UserItem movingItem,
            RoomUnit targetUnit,
            Double zOverride,
            WiredContext ctx) {
        if (room == null || stackItem == null || movingItem == null || targetUnit == null) {
            return;
        }

        ACTIVE_USER_FOLLOWERS
                .computeIfAbsent(targetUnit, key -> new ConcurrentHashMap<>())
                .compute(movingItem.getId(), (key, existing) -> {
                    if (existing != null
                            && existing.roomId == room.getId()
                            && existing.stackItemId == stackItem.getId()) {
                        if (existing.zOverride == null && zOverride != null) {
                            existing.zOverride = zOverride;
                        }
                        existing.ctx = ctx;
                        existing.touch();
                        return existing;
                    }

                    return new UserFollowEntry(room.getId(), stackItem.getId(), movingItem.getId(), zOverride, ctx);
                });
    }

    public static void markUserFollowerProcessed(RoomUnit targetUnit, UserItem movingItem, long moveStatusTimestamp) {
        if (targetUnit == null || movingItem == null || moveStatusTimestamp <= 0L) {
            return;
        }

        ConcurrentHashMap<Integer, UserFollowEntry> followers = ACTIVE_USER_FOLLOWERS.get(targetUnit);
        if (followers == null) {
            return;
        }

        UserFollowEntry entry = followers.get(movingItem.getId());
        if (entry == null) {
            return;
        }

        entry.markProcessed(moveStatusTimestamp);
    }

    public static boolean isUserFollowerProcessed(RoomUnit targetUnit, UserItem movingItem, long moveStatusTimestamp) {
        if (targetUnit == null || movingItem == null || moveStatusTimestamp <= 0L) {
            return false;
        }

        ConcurrentHashMap<Integer, UserFollowEntry> followers = ACTIVE_USER_FOLLOWERS.get(targetUnit);
        if (followers == null) {
            return false;
        }

        UserFollowEntry entry = followers.get(movingItem.getId());
        if (entry == null) {
            return false;
        }

        return entry.lastProcessedMoveTimestamp == moveStatusTimestamp;
    }

    public static void processUserFollowers(Room room, Collection<RoomUnit> roomUnits) {
        if (room == null || roomUnits == null || roomUnits.isEmpty()) {
            return;
        }

        for (RoomUnit roomUnit : roomUnits) {
            if (roomUnit == null) {
                continue;
            }

            ConcurrentHashMap<Integer, UserFollowEntry> followers = ACTIVE_USER_FOLLOWERS.get(roomUnit);
            if (followers == null || followers.isEmpty()) {
                continue;
            }

            if (!roomUnit.hasStatus(RoomUnitStatus.MOVE) || roomUnit.getCurrentLocation() == null) {
                ACTIVE_USER_FOLLOWERS.remove(roomUnit, followers);
                continue;
            }

            long moveStatusTimestamp = roomUnit.getMoveStatusTimestamp();
            List<Integer> toRemove = new ArrayList<>();

            if (shouldSettleFollowersForNewStep(followers, moveStatusTimestamp)) {
                settleUserFollowers(room, followers);
            }

            List<Map.Entry<Integer, UserFollowEntry>> orderedFollowers = new ArrayList<>(followers.entrySet());
            orderedFollowers.sort(Comparator.comparingDouble((Map.Entry<Integer, UserFollowEntry> followerEntry) -> {
                        UserFollowEntry entry = followerEntry.getValue();
                        return (entry != null && entry.zOverride != null) ? entry.zOverride : Double.MAX_VALUE;
                    })
                    .thenComparingInt(Map.Entry::getKey));

            for (Map.Entry<Integer, UserFollowEntry> followerEntry : orderedFollowers) {
                UserFollowEntry entry = followerEntry.getValue();

                if (entry == null || entry.roomId != room.getId() || entry.expiresAt < System.currentTimeMillis()) {
                    toRemove.add(followerEntry.getKey());
                    continue;
                }

                UserItem stackItem = room.getUserItem(entry.stackItemId);
                UserItem movingItem = room.getUserItem(entry.movingItemId);

                if (stackItem == null || movingItem == null) {
                    toRemove.add(followerEntry.getKey());
                    continue;
                }

                if (moveStatusTimestamp <= 0L || moveStatusTimestamp == entry.lastProcessedMoveTimestamp) {
                    continue;
                }

                int animationElapsed = resolveMoveStepElapsed(roomUnit);
                int animationDuration = resolveMoveStepDuration(roomUnit);
                Double targetZ = resolveFollowerStackZ(
                        room, movingItem, roomUnit.getCurrentLocation(), movingItem.getRotation());
                FurnitureMovementError error = moveFurni(
                        room,
                        stackItem,
                        movingItem,
                        roomUnit.getCurrentLocation(),
                        movingItem.getRotation(),
                        targetZ,
                        null,
                        false,
                        entry.ctx,
                        animationDuration,
                        animationElapsed,
                        WiredMovementsComposer.FURNI_ANCHOR_USER,
                        roomUnit.getId());

                if (error != FurnitureMovementError.NONE && entry.zOverride != null) {
                    error = moveFurni(
                            room,
                            stackItem,
                            movingItem,
                            roomUnit.getCurrentLocation(),
                            movingItem.getRotation(),
                            entry.zOverride,
                            null,
                            false,
                            entry.ctx,
                            animationDuration,
                            animationElapsed,
                            WiredMovementsComposer.FURNI_ANCHOR_USER,
                            roomUnit.getId());
                }

                if (error == FurnitureMovementError.INVALID_MOVE) {
                    toRemove.add(followerEntry.getKey());
                    continue;
                }

                entry.markProcessed(moveStatusTimestamp);
            }

            for (Integer movingItemId : toRemove) {
                followers.remove(movingItemId);
            }

            purgeExpiredFollowers(roomUnit, followers, true);
        }
    }

    public static boolean hasNoAnimationExtra(Room room, UserItem stackItem) {
        return getNoAnimationExtra(room, stackItem) != null;
    }

    public static int getAnimationDuration(Room room, UserItem stackItem, int fallbackDuration) {
        WiredExtraAnimationTime extra = getAnimationTimeExtra(room, stackItem);
        return (extra != null) ? extra.getDurationMs() : fallbackDuration;
    }

    public static WiredMovementPhysics getUserMovementPhysics(Room room, UserItem stackItem, WiredContext ctx) {
        if (room == null || stackItem == null) {
            return WiredMovementPhysics.NONE;
        }

        return getMovementPhysics(room, stackItem, null, ctx);
    }

    public static int resolveMoveStepElapsed(RoomUnit roomUnit) {
        if (roomUnit == null) {
            return 0;
        }

        long moveStatusTimestamp = roomUnit.getMoveStatusTimestamp();
        if (moveStatusTimestamp <= 0L) {
            return 0;
        }

        return (int) Math.max(
                0L,
                Math.min(WiredMovementsComposer.DEFAULT_DURATION, System.currentTimeMillis() - moveStatusTimestamp));
    }

    public static int resolveMoveStepDuration(RoomUnit roomUnit) {
        return WiredMovementsComposer.DEFAULT_DURATION;
    }

    public static Double resolveFollowerStackZ(Room room, UserItem movingItem, RoomTile targetTile, int rotation) {
        if (room == null || movingItem == null || targetTile == null || room.getLayout() == null) {
            return null;
        }

        double targetZ = room.getStackHeight(targetTile.x, targetTile.y, false, movingItem);
        Collection<RoomTile> occupiedTiles = room.getLayout()
                .getTilesAt(
                        targetTile,
                        movingItem.getBaseItem().getWidth(),
                        movingItem.getBaseItem().getLength(),
                        rotation);

        if (occupiedTiles == null || occupiedTiles.isEmpty()) {
            return targetZ;
        }

        for (RoomTile occupiedTile : occupiedTiles) {
            if (occupiedTile == null) {
                continue;
            }

            targetZ = Math.max(targetZ, room.getStackHeight(occupiedTile.x, occupiedTile.y, false, movingItem));
        }

        return targetZ;
    }

    private static Integer resolveRemainingMoveDuration(RoomUnit roomUnit, UserItem stackItem, Room room) {
        if (roomUnit == null || stackItem == null || room == null) {
            return null;
        }

        long moveStatusTimestamp = roomUnit.getMoveStatusTimestamp();
        if (moveStatusTimestamp <= 0L) {
            return null;
        }

        int configuredDuration = getAnimationDuration(room, stackItem, WiredMovementsComposer.DEFAULT_DURATION);
        int remainingStepDuration = (int) Math.max(
                50L,
                WiredMovementsComposer.DEFAULT_DURATION
                        - Math.max(0L, System.currentTimeMillis() - moveStatusTimestamp));
        return Math.min(configuredDuration, remainingStepDuration);
    }

    private static boolean shouldSettleFollowersForNewStep(
            ConcurrentHashMap<Integer, UserFollowEntry> followers, long moveStatusTimestamp) {
        if (followers == null || followers.isEmpty() || moveStatusTimestamp <= 0L) {
            return false;
        }

        for (UserFollowEntry entry : followers.values()) {
            if (entry != null
                    && entry.lastProcessedMoveTimestamp > 0L
                    && entry.lastProcessedMoveTimestamp != moveStatusTimestamp) {
                return true;
            }
        }

        return false;
    }

    private static void settleUserFollowers(Room room, ConcurrentHashMap<Integer, UserFollowEntry> followers) {
        if (room == null || followers == null || followers.isEmpty()) {
            return;
        }

        List<Map.Entry<Integer, UserFollowEntry>> entriesToSettle = new ArrayList<>(followers.entrySet());
        entriesToSettle.sort(Comparator.comparingDouble((Map.Entry<Integer, UserFollowEntry> followerEntry) -> {
                    UserFollowEntry entry = followerEntry.getValue();
                    return (entry != null && entry.zOverride != null) ? -entry.zOverride : Double.POSITIVE_INFINITY;
                })
                .thenComparingInt(Map.Entry::getKey));

        for (Map.Entry<Integer, UserFollowEntry> followerEntry : entriesToSettle) {
            UserFollowEntry entry = followerEntry.getValue();

            if (entry == null || entry.roomId != room.getId()) {
                continue;
            }

            UserItem movingItem = room.getUserItem(entry.movingItemId);
            UserItem stackItem = room.getUserItem(entry.stackItemId);
            if (movingItem == null || room.getLayout() == null) {
                continue;
            }

            RoomTile currentTile = room.getLayout().getTile(movingItem.getX(), movingItem.getY());
            if (currentTile == null) {
                continue;
            }

            Double targetZ = (double) room.getLayout().getHeightAtSquare(currentTile.x, currentTile.y);

            if (stackItem != null) {
                FurnitureMovementError error = moveFurni(
                        room,
                        stackItem,
                        movingItem,
                        currentTile,
                        movingItem.getRotation(),
                        targetZ,
                        null,
                        false,
                        entry.ctx,
                        WiredMovementsComposer.DEFAULT_DURATION,
                        0,
                        WiredMovementsComposer.FURNI_ANCHOR_NONE,
                        0);

                if (error == FurnitureMovementError.NONE) {
                    continue;
                }
            }

            FurnitureMovementError error =
                    room.moveFurniTo(movingItem, currentTile, movingItem.getRotation(), targetZ, null, true, false);

            if (error != FurnitureMovementError.NONE) {
                room.moveFurniTo(movingItem, currentTile, movingItem.getRotation(), null, true, false);
            }
        }
    }

    private static void purgeExpiredFollowers(
            RoomUnit roomUnit, ConcurrentHashMap<Integer, UserFollowEntry> followers, boolean removeEmpty) {
        if (followers == null) {
            return;
        }

        long now = System.currentTimeMillis();
        followers.entrySet().removeIf(entry -> entry.getValue() == null || entry.getValue().expiresAt < now);

        if (removeEmpty && followers.isEmpty()) {
            ACTIVE_USER_FOLLOWERS.remove(roomUnit, followers);
        }
    }

    static int resolveProjectileRotation(
            Room room, UserItem stackItem, UserItem movingItem, RoomTile targetTile, int rotation) {
        WiredExtraProjectile projectile = getProjectile(room, stackItem, movingItem);

        return (projectile == null)
                ? rotation
                : projectile.resolveRotation(
                        movingItem, movingItem.getX(), movingItem.getY(), targetTile.x, targetTile.y, rotation);
    }

    private static WiredExtraProjectile getProjectile(Room room, UserItem stackItem, UserItem movingItem) {
        Collection<InteractionWiredExtra> extras = getMovementExtras(room, stackItem);
        if (extras == null) {
            return null;
        }

        for (InteractionWiredExtra extra : extras) {
            if (extra instanceof WiredExtraProjectile projectile && projectile.appliesTo(movingItem)) {
                return projectile;
            }
        }

        return null;
    }

    private static void launchProjectile(
            Room room,
            UserItem movingItem,
            RoomTile oldLocation,
            double oldZ,
            int durationMs,
            WiredExtraProjectile projectile) {
        WiredProjectileFlights flights = room.getWiredRuntime().getProjectileFlights();
        RoomLayout layout = room.getLayout();
        int itemId = movingItem.getId();

        flights.begin(
                itemId,
                WiredProjectileFlight.launch(
                        oldLocation.x,
                        oldLocation.y,
                        (int) Math.round(oldZ * 100),
                        movingItem.getX(),
                        movingItem.getY(),
                        (int) Math.round(movingItem.getZ() * 100),
                        flights.now(),
                        durationMs,
                        projectile.getVariablesMask(),
                        (x, y) -> {
                            RoomTile tile = (layout == null) ? null : layout.getTile((short) x, (short) y);
                            return (tile == null)
                                    ? 0
                                    : room.getRoomUnitsAt(tile).size();
                        },
                        (x, y) -> {
                            int count = 0;
                            for (UserItem item : room.getItemsAt(x, y)) {
                                if (item != null && item.getId() != itemId) count++;
                            }
                            return count;
                        }));
        WiredProjectileWatcher.ensure(room);
    }

    /** The jump strength of the avatars the stack moves: its movement curve's, when that is a jump. */
    public static int getUserJumpStrength(Room room, UserItem stackItem, WiredContext ctx) {
        Collection<InteractionWiredExtra> extras = getMovementExtras(room, stackItem);
        if (extras == null) {
            return 0;
        }

        for (InteractionWiredExtra extra : extras) {
            if (extra instanceof WiredExtraMovementCurve curve) {
                return (curve.getCurveType() == WiredExtraMovementCurve.CURVE_JUMP) ? curve.getStyleIntensity(ctx) : 0;
            }
        }

        return 0;
    }

    private static boolean hasMovementBehaviorExtra(Room room, UserItem stackItem) {
        Collection<InteractionWiredExtra> extras = getMovementExtras(room, stackItem);
        if (extras == null || extras.isEmpty()) {
            return false;
        }

        for (InteractionWiredExtra extra : extras) {
            if (extra instanceof WiredExtraMoveCarryUsers
                    || extra instanceof WiredExtraMoveNoAnimation
                    || extra instanceof WiredExtraAnimationTime
                    || extra instanceof WiredExtraMovePhysics
                    || extra instanceof WiredExtraMovementCurve
                    || extra instanceof WiredExtraProjectile) {
                return true;
            }
        }

        return false;
    }

    private static CarryContext prepareCarryContext(
            Room room, UserItem stackItem, UserItem movingItem, WiredContext ctx) {
        WiredExtraMoveCarryUsers extra = getActiveExtra(room, stackItem);

        if (extra == null || ctx == null || room.getLayout() == null) {
            return CarryContext.disabled();
        }

        RoomTile anchorTile = room.getLayout().getTile(movingItem.getX(), movingItem.getY());
        if (anchorTile == null) {
            return CarryContext.disabled();
        }

        Collection<RoomTile> occupiedTiles = room.getLayout()
                .getTilesAt(
                        anchorTile,
                        movingItem.getBaseItem().getWidth(),
                        movingItem.getBaseItem().getLength(),
                        movingItem.getRotation());

        if (occupiedTiles == null || occupiedTiles.isEmpty()) {
            return CarryContext.disabled();
        }

        Collection<RoomUnit> targetUsers = resolveUsers(room, ctx, extra.getUserSource());
        if (targetUsers == null || targetUsers.isEmpty()) {
            return CarryContext.disabled();
        }

        List<CarriedRoomUnit> carriedUnits = new ArrayList<>();
        HashSet<Integer> carriedIds = new HashSet<>();

        for (RoomUnit roomUnit : targetUsers) {
            if (!isEligibleUser(room, movingItem, roomUnit, occupiedTiles, extra.getCarryMode())) {
                continue;
            }

            CarriedRoomUnit carriedRoomUnit = new CarriedRoomUnit(
                    roomUnit,
                    roomUnit.getCurrentLocation(),
                    roomUnit.getZ(),
                    roomUnit.getZ() - getCarrySurfaceZ(movingItem, roomUnit, roomUnit.getZ()),
                    roomUnit.getX() - anchorTile.x,
                    roomUnit.getY() - anchorTile.y);

            carriedUnits.add(carriedRoomUnit);
            carriedIds.add(roomUnit.getId());
        }

        if (carriedUnits.isEmpty()) {
            return CarryContext.disabled();
        }

        return new CarryContext(true, carriedUnits, carriedIds);
    }

    /**
     * The furni resting on {@code base}, directly or on another furni that does, lowest first: each stands with its
     * bottom on the top of one of them and covers a tile of it. Stack helpers keep their own height and stay.
     */
    static List<UserItem> stackedOn(UserItem base, Collection<UserItem> floorItems) {
        if (base.getBaseItem() == null) return List.of();

        // Each footprint and top is worked out once: a wired altitude loop asks this on every firing, and the scan
        // below compares every candidate with every carrier.
        List<StackPiece> candidates = new ArrayList<>();
        for (UserItem item : floorItems) {
            if (item != base
                    && item.getBaseItem() != null
                    && item.getZ() >= base.getZ()
                    && !(item instanceof InteractionStackHelper)
                    && !(item instanceof InteractionStackWalkHelper)) {
                candidates.add(StackPiece.of(item));
            }
        }
        candidates.sort(Comparator.comparingDouble(piece -> piece.item().getZ()));

        List<StackPiece> carriers = new ArrayList<>();
        carriers.add(StackPiece.of(base));
        boolean added = true;
        while (added) {
            added = false;
            for (java.util.Iterator<StackPiece> it = candidates.iterator(); it.hasNext(); ) {
                StackPiece piece = it.next();
                for (StackPiece carrier : carriers) {
                    if (Math.abs(piece.item().getZ() - carrier.top()) <= STACK_TOLERANCE
                            && piece.footprint().intersects(carrier.footprint())) {
                        carriers.add(piece);
                        it.remove();
                        added = true;
                        break;
                    }
                }
            }
        }

        List<UserItem> stacked = new ArrayList<>(carriers.size() - 1);
        for (int i = 1; i < carriers.size(); i++) {
            stacked.add(carriers.get(i).item());
        }
        stacked.sort(Comparator.comparingDouble(UserItem::getZ));
        return stacked;
    }

    /** A furni of a stack with the tiles it covers and the height of its top, read once. */
    private record StackPiece(UserItem item, java.awt.Rectangle footprint, double top) {
        static StackPiece of(UserItem item) {
            return new StackPiece(
                    item, WiredMoveCarryHelper.footprint(item), item.getZ() + Item.getCurrentHeight(item));
        }
    }

    private static java.awt.Rectangle footprint(UserItem item) {
        return RoomLayout.getRectangle(
                item.getX(),
                item.getY(),
                item.getBaseItem().getWidth(),
                item.getBaseItem().getLength(),
                item.getRotation());
    }

    /**
     * Moves the stacked furni by the base's change in height, each kept between the floor and the height limit: the
     * top one first going up and the bottom one first going down, so each lands where the one under it still is or
     * already went. A furni that cannot follow stays where it is. Animated, each gets a movement of {@code duration}
     * in {@code movements}; without animation (the no-animation add-on) it is updated in place at once.
     */
    private static void moveStack(
            Room room,
            List<UserItem> stacked,
            double delta,
            List<WiredMovementsComposer.MovementData> movements,
            int duration,
            boolean animate) {
        if (delta == 0.0D || room.getLayout() == null) {
            return;
        }

        List<UserItem> order = new ArrayList<>(stacked);
        if (delta > 0.0D) {
            Collections.reverse(order);
        }

        for (UserItem item : order) {
            RoomTile tile = room.getLayout().getTile(item.getX(), item.getY());
            if (tile == null) {
                continue;
            }

            double oldZ = item.getZ();
            double newZ = Math.max(
                    room.getLayout().getHeightAtSquare(tile.x, tile.y),
                    Math.min(RoomFurniHeightLimit.current(), oldZ + delta));
            if (Double.compare(newZ, oldZ) == 0
                    || room.moveFurniTo(item, tile, item.getRotation(), newZ, null, !animate, false)
                            != FurnitureMovementError.NONE
                    || !animate) {
                continue;
            }

            room.getWiredRuntime().markFurnitureMoving(item, duration);
            movements.add(WiredMovementsComposer.furniMovement(
                    item.getId(),
                    tile.x,
                    tile.y,
                    tile.x,
                    tile.y,
                    oldZ,
                    item.getZ(),
                    item.getRotation(),
                    duration,
                    0,
                    WiredMovementsComposer.FURNI_ANCHOR_NONE,
                    0));
        }
    }

    private static boolean isSameTile(RoomTile a, RoomTile b) {
        return a != null && b != null && a.x == b.x && a.y == b.y;
    }

    /** Whether the furni covers the same tiles before and after: an altitude write, or a turn that keeps its tiles. */
    static boolean keepsFootprint(Room room, UserItem movingItem, RoomTile targetTile, int rotation) {
        if (room == null || room.getLayout() == null || movingItem == null || movingItem.getBaseItem() == null) {
            return false;
        }

        if (movingItem.getRotation() == rotation) {
            return true;
        }

        int width = movingItem.getBaseItem().getWidth();
        int length = movingItem.getBaseItem().getLength();

        return sameTiles(
                room.getLayout().getTilesAt(targetTile, width, length, movingItem.getRotation()),
                room.getLayout().getTilesAt(targetTile, width, length, rotation));
    }

    static boolean sameTiles(Collection<RoomTile> before, Collection<RoomTile> after) {
        if (before == null || after == null || before.size() != after.size()) {
            return false;
        }

        Set<Long> covered = new HashSet<>();
        for (RoomTile tile : before) {
            if (tile != null) covered.add(((long) tile.x << 32) | (tile.y & 0xffffffffL));
        }

        for (RoomTile tile : after) {
            if (tile == null || !covered.contains(((long) tile.x << 32) | (tile.y & 0xffffffffL))) {
                return false;
            }
        }

        return true;
    }

    /** One unit a lift takes along: {@code stepping} when its announced walk step ends on the furni. */
    record LiftedUnit(RoomUnit unit, boolean stepping, boolean riding, RoomUnit rider) {
        /** The unit whose tile this one shares: its rider for a horse, else itself. */
        RoomUnit anchor() {
            return this.rider != null ? this.rider : this.unit;
        }
    }

    /**
     * The units a furni holds up, other than the users and bots sitting or lying on a seat or bed (seatedRiders), in
     * the order their entries are sent: the users and bots directly on it (standing, or sitting and lying there with
     * :sit or :lay), the ones who asked to walk away but have not taken a step yet, the ones whose announced step
     * ends on it, a rider followed by his horse, and then the pets on it in any pose. A user on a rug stacked on the
     * furni has the rug as his height source and is left to the tile update.
     */
    static List<LiftedUnit> liftedUnits(Room room, UserItem movingItem) {
        List<LiftedUnit> lifted = new ArrayList<>();

        if (room == null || movingItem == null || movingItem.getBaseItem() == null || room.getLayout() == null) {
            return lifted;
        }

        RoomTile anchorTile = room.getLayout().getTile(movingItem.getX(), movingItem.getY());
        if (anchorTile == null) {
            return lifted;
        }

        Collection<RoomTile> occupiedTiles = room.getLayout()
                .getTilesAt(
                        anchorTile,
                        movingItem.getBaseItem().getWidth(),
                        movingItem.getBaseItem().getLength(),
                        movingItem.getRotation());

        if (occupiedTiles == null || occupiedTiles.isEmpty()) {
            return lifted;
        }

        // A user or bot sitting or lying on a seat or bed rides along through seatedRiders; one that sits or lies
        // (:sit, :lay) on any other furni is held up by it like a stander.
        boolean seat =
                movingItem.getBaseItem().allowSit() || movingItem.getBaseItem().allowLay();
        List<RoomUnit> pets = new ArrayList<>();
        Set<Integer> listed = new HashSet<>();

        for (RoomUnit roomUnit : room.getRoomUnits()) {
            if (roomUnit == null
                    || roomUnit.getCurrentLocation() == null
                    || !roomUnit.isInRoom()
                    || !occupiesMovingFurni(occupiedTiles, roomUnit)) {
                continue;
            }

            // A pet sits and lies wherever it likes: whatever its pose, the furni holds it up. Pets are listed after
            // the others, so a horse comes with its rider and is not listed twice.
            if (roomUnit.getRoomUnitType() == RoomUnitType.PET) {
                pets.add(roomUnit);
                continue;
            }

            if ((roomUnit.getRoomUnitType() != RoomUnitType.USER && roomUnit.getRoomUnitType() != RoomUnitType.BOT)
                    || (seat && (roomUnit.hasStatus(RoomUnitStatus.SIT) || roomUnit.hasStatus(RoomUnitStatus.LAY)))) {
                continue;
            }

            RoomUnit horse = riddenUnit(room, roomUnit);

            // A rider is one unit above his horse, and it is the horse the furni holds up.
            if (!isHeldUpBy(room, movingItem, roomUnit, horse != null ? RIDER_HEIGHT : 0.0D)) {
                continue;
            }

            // The current location of a walker is the tile his announced step ends on.
            boolean stepping = roomUnit.hasStatus(RoomUnitStatus.MOVE);

            lifted.add(new LiftedUnit(roomUnit, stepping, horse != null, null));
            listed.add(roomUnit.getId());
            if (horse != null) {
                lifted.add(new LiftedUnit(horse, stepping, false, roomUnit));
                listed.add(horse.getId());
            }
        }

        for (RoomUnit pet : pets) {
            if (!listed.contains(pet.getId()) && room.getTopItemAt(pet.getX(), pet.getY()) == movingItem) {
                lifted.add(new LiftedUnit(pet, pet.hasStatus(RoomUnitStatus.MOVE), false, null));
            }
        }

        return lifted;
    }

    /** The horse this unit rides, when it is a user on one. */
    private static RoomUnit riddenUnit(Room room, RoomUnit roomUnit) {
        User user = room.getUser(roomUnit);

        if (user == null || user.getUserInfo() == null || user.getUserInfo().getRiding() == null) {
            return null;
        }

        return user.getUserInfo().getRiding().getRoomUnit();
    }

    private static boolean isHeldUpBy(Room room, UserItem movingItem, RoomUnit roomUnit, double above) {
        if (room.getTopItemAt(roomUnit.getX(), roomUnit.getY()) == movingItem) {
            return true;
        }

        double feetZ = roomUnit.getZ() - above;
        return Math.abs(feetZ - getCarrySurfaceZ(movingItem, roomUnit, feetZ)) <= DIRECT_HEIGHT_TOLERANCE;
    }

    /**
     * Everyone a furni that stays on its tile takes along, carried without a carry-users extra: the users sitting or
     * lying on it and the units it holds up (see {@link #liftedUnits}).
     */
    private static CarryContext prepareInPlaceCarryContext(Room room, UserItem movingItem, List<UserItem> stacked) {
        List<RoomUnit> seated = seatedRiders(room, movingItem);
        List<LiftedUnit> lifted = new ArrayList<>(liftedUnits(room, movingItem));
        List<RoomUnit> stackSeated = new ArrayList<>();

        // The units on the furni stacked on it go along too, by the same height: each keeps its height above the base.
        for (UserItem item : stacked) {
            for (RoomUnit roomUnit : seatedRiders(room, item)) {
                stackSeated.add(roomUnit);
                lifted.add(new LiftedUnit(roomUnit, false, false, null));
            }
            lifted.addAll(liftedUnits(room, item));
        }

        if (seated.isEmpty() && lifted.isEmpty()) {
            return CarryContext.disabled();
        }

        // The carry holds the rider's status back while the seat animates, and a repeater keeps renewing that, so the
        // status that sat the user down would never reach the clients: send it once as the ride starts.
        List<RoomUnit> riders = new ArrayList<>(seated);
        riders.addAll(stackSeated);
        List<RoomUnit> unannounced = ridersToAnnounce(riders);
        if (!unannounced.isEmpty()) {
            room.sendComposer(new RoomUserStatusComposer(unannounced, true).compose());
        }

        RoomTile anchorTile = room.getLayout().getTile(movingItem.getX(), movingItem.getY());
        List<CarriedRoomUnit> carriedUnits = new ArrayList<>();
        HashSet<Integer> carriedIds = new HashSet<>();

        for (RoomUnit roomUnit : seated) {
            carriedUnits.add(new CarriedRoomUnit(
                    roomUnit,
                    roomUnit.getCurrentLocation(),
                    roomUnit.getZ(),
                    roomUnit.getZ() - getCarrySurfaceZ(movingItem, roomUnit, roomUnit.getZ()),
                    roomUnit.getX() - anchorTile.x,
                    roomUnit.getY() - anchorTile.y));
            carriedIds.add(roomUnit.getId());
        }

        for (LiftedUnit unit : lifted) {
            if (carriedIds.add(unit.unit().getId())) {
                carriedUnits.add(liftedRoomUnit(movingItem, unit));
            }
        }

        return new CarryContext(true, carriedUnits, carriedIds);
    }

    /**
     * Where a lifted unit comes from and how far above the furni it is. A unit that stands starts where it is; one
     * whose step ends on the furni starts on the tile it left, at that tile's height. A horse is one unit under its
     * rider on both ends.
     */
    private static CarriedRoomUnit liftedRoomUnit(UserItem movingItem, LiftedUnit lifted) {
        RoomUnit anchor = lifted.anchor();
        boolean horse = lifted.rider() != null;
        double riderAbove = lifted.riding() ? RIDER_HEIGHT : 0.0D;
        double unitZ = horse ? anchor.getZ() - RIDER_HEIGHT : lifted.unit().getZ();
        RoomTile from = anchor.getCurrentLocation();
        double fromZ = unitZ;

        if (lifted.stepping() && anchor.getPreviousLocation() != null) {
            from = anchor.getPreviousLocation();
            fromZ = from.getStackHeight() + riderAbove;
        }

        return new CarriedRoomUnit(
                lifted.unit(), from, fromZ, unitZ - movingItem.getZ(), 0, 0, anchor, lifted.stepping(), unitZ);
    }

    /** The riders whose status is not held back yet: their ride starts now, so the clients may not know they sit. */
    static List<RoomUnit> ridersToAnnounce(List<RoomUnit> riders) {
        List<RoomUnit> unannounced = new ArrayList<>();

        for (RoomUnit roomUnit : riders) {
            if (!shouldSuppressStatusComposer(roomUnit)) {
                unannounced.add(roomUnit);
            }
        }

        return unannounced;
    }

    /** The users sitting or lying directly on a seat or bed furni (not walking, not riding a pet). */
    static List<RoomUnit> seatedRiders(Room room, UserItem movingItem) {
        List<RoomUnit> riders = new ArrayList<>();

        if (room == null || movingItem == null || movingItem.getBaseItem() == null || room.getLayout() == null) {
            return riders;
        }

        if (!movingItem.getBaseItem().allowSit() && !movingItem.getBaseItem().allowLay()) {
            return riders;
        }

        RoomTile anchorTile = room.getLayout().getTile(movingItem.getX(), movingItem.getY());
        if (anchorTile == null) {
            return riders;
        }

        Collection<RoomTile> occupiedTiles = room.getLayout()
                .getTilesAt(
                        anchorTile,
                        movingItem.getBaseItem().getWidth(),
                        movingItem.getBaseItem().getLength(),
                        movingItem.getRotation());

        if (occupiedTiles == null || occupiedTiles.isEmpty()) {
            return riders;
        }

        for (RoomUnit roomUnit : room.getRoomUnits()) {
            if (roomUnit != null
                    && (roomUnit.hasStatus(RoomUnitStatus.SIT) || roomUnit.hasStatus(RoomUnitStatus.LAY))
                    && isEligibleUser(
                            room,
                            movingItem,
                            roomUnit,
                            occupiedTiles,
                            WiredExtraMoveCarryUsers.MODE_DIRECTLY_ON_FURNI)) {
                riders.add(roomUnit);
            }
        }

        return riders;
    }

    private static Collection<RoomUnit> resolveUsers(Room room, WiredContext ctx, int userSource) {
        if (userSource == WiredExtraMoveCarryUsers.SOURCE_ALL_ROOM_USERS) {
            return new ArrayList<>(room.getRoomUnits());
        }

        return WiredSourceUtil.resolveUsers(ctx, userSource);
    }

    private static boolean isEligibleUser(
            Room room, UserItem movingItem, RoomUnit roomUnit, Collection<RoomTile> occupiedTiles, int carryMode) {
        // A bot rides along as an avatar does; a pet does not.
        if (roomUnit == null
                || (roomUnit.getRoomUnitType() != RoomUnitType.USER && roomUnit.getRoomUnitType() != RoomUnitType.BOT)
                || roomUnit.getCurrentLocation() == null
                || !roomUnit.isInRoom()
                || roomUnit.isWalking()) {
            return false;
        }

        User user = room.getUser(roomUnit);
        if (user != null && user.getUserInfo() != null && user.getUserInfo().getRiding() != null) {
            return false;
        }

        if (!occupiesMovingFurni(occupiedTiles, roomUnit)) {
            return false;
        }

        if (carryMode == WiredExtraMoveCarryUsers.MODE_DIRECTLY_ON_FURNI) {
            return isDirectlyOnMovingFurni(room, movingItem, roomUnit);
        }

        return true;
    }

    private static boolean isDirectlyOnMovingFurni(Room room, UserItem movingItem, RoomUnit roomUnit) {
        UserItem topItem = room.getTopItemAt(roomUnit.getX(), roomUnit.getY());
        if (topItem == movingItem) {
            return true;
        }

        double carrySurfaceZ = getCarrySurfaceZ(movingItem, roomUnit, roomUnit.getZ());
        return Math.abs(roomUnit.getZ() - carrySurfaceZ) <= DIRECT_HEIGHT_TOLERANCE;
    }

    private static boolean occupiesMovingFurni(Collection<RoomTile> occupiedTiles, RoomUnit roomUnit) {
        for (RoomTile occupiedTile : occupiedTiles) {
            if (occupiedTile != null && occupiedTile.x == roomUnit.getX() && occupiedTile.y == roomUnit.getY()) {
                return true;
            }
        }

        return false;
    }

    private static FurnitureMovementError getBlockingUnitError(
            Room room,
            UserItem movingItem,
            RoomTile targetTile,
            int rotation,
            CarryContext carryContext,
            WiredMovementPhysics movementPhysics) {
        Collection<RoomTile> occupiedTiles = room.getLayout()
                .getTilesAt(
                        targetTile,
                        movingItem.getBaseItem().getWidth(),
                        movingItem.getBaseItem().getLength(),
                        rotation);

        if (occupiedTiles == null || occupiedTiles.isEmpty()) {
            return FurnitureMovementError.NONE;
        }

        for (RoomTile tile : occupiedTiles) {
            for (RoomUnit roomUnit : room.getRoomUnits(tile)) {
                if (roomUnit == null || carryContext.carriedUserIds.contains(roomUnit.getId())) {
                    continue;
                }

                if (movementPhysics.shouldIgnoreUser(roomUnit)) {
                    continue;
                }

                switch (roomUnit.getRoomUnitType()) {
                    case BOT:
                        return FurnitureMovementError.TILE_HAS_BOTS;
                    case PET:
                        return FurnitureMovementError.TILE_HAS_PETS;
                    case USER:
                    default:
                        return FurnitureMovementError.TILE_HAS_USERS;
                }
            }
        }

        return FurnitureMovementError.NONE;
    }

    private static void sendAnimatedMove(
            Room room,
            UserItem movingItem,
            RoomTile oldLocation,
            double oldZ,
            RoomTile targetTile,
            int rotation,
            CarryContext carryContext,
            int animationDuration,
            int animationElapsed,
            int anchorType,
            int anchorId,
            int jumpStrength,
            List<WiredMovementsComposer.MovementData> stackMovements) {
        List<CarriedUnitMove> carriedMoves = getCarriedUnitMoves(room, movingItem, targetTile, rotation, carryContext);
        List<WiredMovementsComposer.MovementData> movements = new ArrayList<>();
        movements.add(WiredMovementsComposer.furniMovement(
                movingItem.getId(),
                oldLocation.x,
                oldLocation.y,
                targetTile.x,
                targetTile.y,
                oldZ,
                movingItem.getZ(),
                movingItem.getRotation(),
                animationDuration,
                animationElapsed,
                anchorType,
                anchorId));
        movements.addAll(stackMovements);

        for (CarriedUnitMove carriedMove : carriedMoves) {
            movements.add(carriedUnitMovement(carriedMove, animationDuration));
        }

        if (jumpStrength != 0 && !carriedMoves.isEmpty()) {
            List<Integer> carriedIds = new ArrayList<>(carriedMoves.size());
            for (CarriedUnitMove carriedMove : carriedMoves) {
                carriedIds.add(carriedMove.roomUnit.getId());
            }
            WiredMoveStyleHelper.broadcastUnits(room, carriedIds, WiredMoveStyleHelper.STYLE_JUMP, jumpStrength);
        }

        List<WiredMovementsComposer.MovementData> collectedMovements = COLLECTED_MOVEMENTS.get();

        if (collectedMovements != null) {
            for (WiredMovementsComposer.MovementData movement : movements) {
                collect(collectedMovements, movement);
            }
        } else {
            room.sendComposer(new WiredMovementsComposer(movements).compose());
        }

        for (CarriedUnitMove carriedMove : carriedMoves) {
            updateCarriedUnitState(carriedMove);
        }
    }

    /**
     * The movement entry of a unit that goes with a furni: a slide, with its status held back while it lasts; a unit in
     * a walk step keeps walking, from the tile it left to its step's tile at the new height, and its status is not held.
     */
    private static WiredMovementsComposer.MovementData carriedUnitMovement(CarriedUnitMove carriedMove, int duration) {
        RoomUnit roomUnit = carriedMove.roomUnit;

        if (carriedMove.stepping) {
            return WiredMovementsComposer.userWalkMovement(
                    roomUnit.getId(),
                    carriedMove.oldLocation.x,
                    carriedMove.oldLocation.y,
                    carriedMove.destinationTile.x,
                    carriedMove.destinationTile.y,
                    carriedMove.oldZ,
                    carriedMove.newZ,
                    roomUnit.getBodyRotation().getValue(),
                    roomUnit.getHeadRotation().getValue(),
                    duration);
        }

        suppressStatusComposer(roomUnit, duration);
        return WiredMovementsComposer.userSlideMovement(
                roomUnit.getId(),
                carriedMove.oldLocation.x,
                carriedMove.oldLocation.y,
                carriedMove.destinationTile.x,
                carriedMove.destinationTile.y,
                carriedMove.oldZ,
                carriedMove.newZ,
                roomUnit.getBodyRotation().getValue(),
                roomUnit.getHeadRotation().getValue(),
                duration);
    }

    /** A walker lifted during its step stays where the step put it: only its height, and the step's, change. */
    private static void liftSteppingUnit(CarriedUnitMove carriedMove) {
        RoomUnit roomUnit = carriedMove.roomUnit;
        roomUnit.setZ(carriedMove.newZ);

        // Written into the map directly: the step is the same one, so its start time stays.
        if (roomUnit.hasStatus(RoomUnitStatus.MOVE)) {
            roomUnit.getStatusMap()
                    .put(
                            RoomUnitStatus.MOVE,
                            carriedMove.destinationTile.x + "," + carriedMove.destinationTile.y + ","
                                    + carriedMove.newZ);
        }
    }

    private static void applyInstantCarryState(
            Room room, UserItem movingItem, RoomTile targetTile, int rotation, CarryContext carryContext) {
        if (!carryContext.active || room == null || movingItem == null || targetTile == null) {
            return;
        }

        List<CarriedUnitMove> carriedMoves = getCarriedUnitMoves(room, movingItem, targetTile, rotation, carryContext);

        for (CarriedUnitMove carriedMove : carriedMoves) {
            updateCarriedUnitStateInstant(carriedMove);

            User user = carriedMove.stepping ? null : room.getUser(carriedMove.roomUnit);
            if (user != null && shouldRefreshPostureWithTileUpdate(carriedMove.roomUnit)) {
                Set<User> movedUsers = new HashSet<>();
                movedUsers.add(user);
                room.updateUsersAt(carriedMove.destinationTile.x, carriedMove.destinationTile.y, movedUsers);
            }

            room.sendComposer(new RoomUserStatusComposer(carriedMove.roomUnit).compose());
        }
    }

    private static List<CarriedUnitMove> getCarriedUnitMoves(
            Room room, UserItem movingItem, RoomTile targetTile, int rotation, CarryContext carryContext) {
        List<CarriedUnitMove> carriedMoves = new ArrayList<>();

        if (!carryContext.active) {
            return carriedMoves;
        }

        Collection<RoomTile> occupiedTiles = room.getLayout()
                .getTilesAt(
                        targetTile,
                        movingItem.getBaseItem().getWidth(),
                        movingItem.getBaseItem().getLength(),
                        rotation);

        for (CarriedRoomUnit carriedRoomUnit : carryContext.carriedUsers) {
            RoomUnit roomUnit = carriedRoomUnit.roomUnit;

            if (roomUnit == null) {
                continue;
            }

            if (carriedRoomUnit.liftAnchor != null) {
                // A lifted unit stays on its tile, or ends its step there; it is lifted whether or not it has a goal.
                RoomTile liftTile = carriedRoomUnit.liftAnchor.getCurrentLocation();
                // A lifted unit keeps its height above the furni's base, whichever of its surfaces held it up.
                double liftedZ = movingItem.getZ() + carriedRoomUnit.heightOffset;

                // A walker's step is only sent again when the furni changed the height it ends at (not for a turn).
                boolean sameStep = carriedRoomUnit.stepping && Double.compare(liftedZ, carriedRoomUnit.standingZ) == 0;

                if (liftTile != null && !sameStep) {
                    carriedMoves.add(new CarriedUnitMove(
                            roomUnit,
                            carriedRoomUnit.oldLocation,
                            carriedRoomUnit.oldZ,
                            liftTile,
                            liftedZ,
                            carriedRoomUnit.stepping));
                }
                continue;
            }

            if (roomUnit.getCurrentLocation() == null || roomUnit.isWalking()) {
                continue;
            }

            RoomTile destinationTile = room.getLayout()
                    .getTile((short) (targetTile.x + carriedRoomUnit.relativeX), (short)
                            (targetTile.y + carriedRoomUnit.relativeY));

            if (destinationTile == null || destinationTile.state == null || !occupiedTiles.contains(destinationTile)) {
                destinationTile = targetTile;
            }

            double carrySurfaceZ = getCarrySurfaceZ(movingItem, roomUnit, carriedRoomUnit.oldZ);
            double newZ = carrySurfaceZ + carriedRoomUnit.heightOffset;
            carriedMoves.add(new CarriedUnitMove(
                    roomUnit, carriedRoomUnit.oldLocation, carriedRoomUnit.oldZ, destinationTile, newZ, false));
        }

        return carriedMoves;
    }

    private static boolean shouldRefreshPostureWithTileUpdate(RoomUnit roomUnit) {
        return roomUnit != null && (roomUnit.hasStatus(RoomUnitStatus.SIT) || roomUnit.hasStatus(RoomUnitStatus.LAY));
    }

    private static double getCarrySurfaceZ(UserItem movingItem, RoomUnit roomUnit, double referenceZ) {
        if (movingItem == null) {
            return referenceZ;
        }

        double baseZ = movingItem.getZ();
        double topZ = baseZ + Item.getCurrentHeight(movingItem);

        if (roomUnit != null && (roomUnit.hasStatus(RoomUnitStatus.SIT) || roomUnit.hasStatus(RoomUnitStatus.LAY))) {
            return baseZ;
        }

        if (movingItem.getBaseItem().allowSit() || movingItem.getBaseItem().allowLay()) {
            return (Math.abs(referenceZ - baseZ) <= Math.abs(referenceZ - topZ)) ? baseZ : topZ;
        }

        return topZ;
    }

    private static void updateCarriedUnitState(CarriedUnitMove carriedMove) {
        if (carriedMove.stepping) {
            liftSteppingUnit(carriedMove);
            return;
        }

        carriedMove.roomUnit.setLocation(carriedMove.destinationTile);
        carriedMove.roomUnit.setZ(carriedMove.newZ);
        carriedMove.roomUnit.setLastRollerTime(System.currentTimeMillis());
        carriedMove.roomUnit.setPreviousLocation(carriedMove.destinationTile);
        carriedMove.roomUnit.setPreviousLocationZ(carriedMove.newZ);

        if (carriedMove.roomUnit.hasStatus(RoomUnitStatus.SIT)) {
            carriedMove.roomUnit.sitUpdate = true;
        }
    }

    private static void updateCarriedUnitStateInstant(CarriedUnitMove carriedMove) {
        if (carriedMove.stepping) {
            liftSteppingUnit(carriedMove);
            carriedMove.roomUnit.statusUpdate(true);
            return;
        }

        carriedMove.roomUnit.setLocation(carriedMove.destinationTile);
        carriedMove.roomUnit.setZ(carriedMove.newZ);
        carriedMove.roomUnit.setPreviousLocation(carriedMove.destinationTile);
        carriedMove.roomUnit.setPreviousLocationZ(carriedMove.newZ);
        carriedMove.roomUnit.statusUpdate(false);

        if (carriedMove.roomUnit.hasStatus(RoomUnitStatus.SIT)) {
            carriedMove.roomUnit.sitUpdate = true;
        }
    }

    static void suppressStatusComposer(RoomUnit roomUnit, int duration) {
        if (roomUnit == null) {
            return;
        }

        long suppressedUntil = System.currentTimeMillis()
                + Math.max(duration, WiredMovementsComposer.DEFAULT_DURATION)
                + STATUS_SUPPRESSION_GRACE_MS;
        // A renewed hold keeps the posture of the first one: that is what the clients were last told.
        SUPPRESSED_STATUS_COMPOSER_UNTIL.compute(
                roomUnit,
                (unit, current) ->
                        new StatusHold(suppressedUntil, current != null ? current.posture() : posture(unit)));
    }

    private static String posture(RoomUnit roomUnit) {
        if (roomUnit.hasStatus(RoomUnitStatus.LAY)) {
            return "lay";
        }

        return roomUnit.hasStatus(RoomUnitStatus.SIT) ? "sit" : "std";
    }

    private static WiredExtraMoveCarryUsers getActiveExtra(Room room, UserItem stackItem) {
        Collection<InteractionWiredExtra> extras = getMovementExtras(room, stackItem);
        if (extras == null || extras.isEmpty()) {
            return null;
        }

        for (InteractionWiredExtra extra : extras) {
            if (extra instanceof WiredExtraMoveCarryUsers) {
                return (WiredExtraMoveCarryUsers) extra;
            }
        }

        return null;
    }

    private static WiredExtraMoveNoAnimation getNoAnimationExtra(Room room, UserItem stackItem) {
        Collection<InteractionWiredExtra> extras = getMovementExtras(room, stackItem);
        if (extras == null || extras.isEmpty()) {
            return null;
        }

        for (InteractionWiredExtra extra : extras) {
            if (extra instanceof WiredExtraMoveNoAnimation) {
                return (WiredExtraMoveNoAnimation) extra;
            }
        }

        return null;
    }

    private static WiredExtraAnimationTime getAnimationTimeExtra(Room room, UserItem stackItem) {
        Collection<InteractionWiredExtra> extras = getMovementExtras(room, stackItem);
        if (extras == null || extras.isEmpty()) {
            return null;
        }

        for (InteractionWiredExtra extra : extras) {
            if (extra instanceof WiredExtraAnimationTime) {
                return (WiredExtraAnimationTime) extra;
            }
        }

        return null;
    }

    private static WiredMovementPhysics getMovementPhysics(
            Room room, UserItem stackItem, UserItem movingItem, WiredContext ctx) {
        WiredExtraMovePhysics extra = getMovementPhysicsExtra(room, stackItem);
        if (extra == null) {
            return WiredMovementPhysics.NONE;
        }

        // Built once per firing: "all room furni" used to be copied twice for every moved furni.
        WiredMovementPhysics physics = null;
        if (ctx != null) {
            CachedPhysics cached = PHYSICS_BY_EXTRA.get(extra);
            if (cached != null && cached.context().get() == ctx) {
                physics = cached.physics();
            }
        }
        if (physics == null) {
            physics = buildMovementPhysics(room, extra, ctx);
            if (ctx != null) {
                PHYSICS_BY_EXTRA.put(extra, new CachedPhysics(new WeakReference<>(ctx), physics));
            }
        }

        return (movingItem != null) ? physics.withoutFurni(movingItem.getId()) : physics;
    }

    private record CachedPhysics(WeakReference<WiredContext> context, WiredMovementPhysics physics) {}

    private static final Map<WiredExtraMovePhysics, CachedPhysics> PHYSICS_BY_EXTRA =
            Collections.synchronizedMap(new WeakHashMap<>());

    private static WiredMovementPhysics buildMovementPhysics(Room room, WiredExtraMovePhysics extra, WiredContext ctx) {
        HashSet<Integer> passThroughFurniIds = new HashSet<>();
        HashSet<Integer> passThroughUserIds = new HashSet<>();
        HashSet<Integer> blockingFurniIds = new HashSet<>();

        if (extra.isMoveThroughFurni()) {
            for (UserItem item : resolveFurniSources(room, ctx, extra.getMoveThroughFurniSource())) {
                if (item != null) {
                    passThroughFurniIds.add(item.getId());
                }
            }
        }

        if (extra.isMoveThroughUsers()) {
            for (RoomUnit roomUnit : resolvePhysicsUsers(room, ctx, extra.getMoveThroughUsersSource())) {
                if (roomUnit != null && roomUnit.getRoomUnitType() == RoomUnitType.USER) {
                    passThroughUserIds.add(roomUnit.getId());
                }
            }
        }

        if (extra.isBlockByFurni()) {
            for (UserItem item : resolveFurniSources(room, ctx, extra.getBlockByFurniSource())) {
                if (item != null) {
                    blockingFurniIds.add(item.getId());
                }
            }
        }

        return new WiredMovementPhysics(
                extra.isKeepAltitude(), passThroughFurniIds, passThroughUserIds, blockingFurniIds);
    }

    private static Collection<UserItem> resolveFurniSources(Room room, WiredContext ctx, int sourceType) {
        if (room == null) {
            return new ArrayList<>();
        }

        if (sourceType == WiredExtraMovePhysics.SOURCE_ALL_ROOM) {
            return new ArrayList<>(room.getFloorItems());
        }

        if (ctx == null) {
            return new ArrayList<>();
        }

        return WiredSourceUtil.resolveItemsRaw(ctx, sourceType, null);
    }

    private static Collection<RoomUnit> resolvePhysicsUsers(Room room, WiredContext ctx, int userSource) {
        if (room == null) {
            return new ArrayList<>();
        }

        if (userSource == WiredExtraMovePhysics.SOURCE_ALL_ROOM) {
            return new ArrayList<>(room.getRoomUnits());
        }

        if (ctx == null) {
            return new ArrayList<>();
        }

        return WiredSourceUtil.resolveUsersRaw(ctx, userSource);
    }

    private static WiredExtraMovePhysics getMovementPhysicsExtra(Room room, UserItem stackItem) {
        Collection<InteractionWiredExtra> extras = getMovementExtras(room, stackItem);
        if (extras == null || extras.isEmpty()) {
            return null;
        }

        for (InteractionWiredExtra extra : extras) {
            if (extra instanceof WiredExtraMovePhysics) {
                return (WiredExtraMovePhysics) extra;
            }
        }

        return null;
    }

    /**
     * A projectile with a curve outranks the movement curve add-on for the furni it moves, as AIR does; a
     * projectile without one leaves the movement curve in charge. The overshoot is the projectile's either way.
     * Returns the jump strength the furni flies with, 0 for none.
     */
    private static int sendMoveStyleHint(
            Room room,
            UserItem stackItem,
            UserItem movingItem,
            WiredContext ctx,
            WiredExtraProjectile projectile,
            int overshoot) {
        int curveStrength = (projectile != null) ? projectile.getCurveStrength() : 0;

        if (curveStrength != 0) {
            WiredMoveStyleHelper.broadcast(
                    room, List.of(movingItem.getId()), WiredMoveStyleHelper.STYLE_JUMP, curveStrength, overshoot);
            return curveStrength;
        }

        Collection<InteractionWiredExtra> extras = getMovementExtras(room, stackItem);
        if (extras == null) {
            return 0;
        }

        for (InteractionWiredExtra extra : extras) {
            if (extra instanceof WiredExtraMovementCurve curve
                    && curve.getCurveType() != WiredExtraMovementCurve.CURVE_LINEAR) {
                int intensity = curve.getStyleIntensity(ctx);
                WiredMoveStyleHelper.broadcast(
                        room, List.of(movingItem.getId()), curve.getCurveType(), intensity, overshoot);
                return (curve.getCurveType() == WiredExtraMovementCurve.CURVE_JUMP) ? intensity : 0;
            }
        }

        WiredMoveStyleHelper.broadcast(
                room, List.of(movingItem.getId()), WiredMoveStyleHelper.STYLE_LINEAR, 0, overshoot);
        return 0;
    }

    private static Collection<InteractionWiredExtra> getMovementExtras(Room room, UserItem stackItem) {
        if (room == null || stackItem == null || room.getRoomSpecialTypes() == null) {
            return null;
        }

        Collection<InteractionWiredExtra> extras =
                room.getRoomSpecialTypes().getExtras(stackItem.getX(), stackItem.getY());
        if (extras == null || extras.isEmpty()) {
            return null;
        }

        return extras;
    }

    private static final class CarryContext {
        private final boolean active;
        private final List<CarriedRoomUnit> carriedUsers;
        private final HashSet<Integer> carriedUserIds;

        private CarryContext(boolean active, List<CarriedRoomUnit> carriedUsers, HashSet<Integer> carriedUserIds) {
            this.active = active;
            this.carriedUsers = carriedUsers;
            this.carriedUserIds = carriedUserIds;
        }

        private static CarryContext disabled() {
            return new CarryContext(false, new ArrayList<>(), new HashSet<>());
        }
    }

    private static final class CarriedRoomUnit {
        private final RoomUnit roomUnit;
        private final RoomTile oldLocation;
        private final double oldZ;
        private final double heightOffset;
        private final int relativeX;
        private final int relativeY;
        /** Set for a unit a furni lifts on its own tile: the unit whose tile it ends on (a horse's rider, or itself). */
        private final RoomUnit liftAnchor;
        /** A lifted unit whose announced walk step ends on the furni. */
        private final boolean stepping;
        /** The height a lifted unit has, or ends its step at, before the lift. */
        private final double standingZ;

        private CarriedRoomUnit(
                RoomUnit roomUnit,
                RoomTile oldLocation,
                double oldZ,
                double heightOffset,
                int relativeX,
                int relativeY) {
            this(roomUnit, oldLocation, oldZ, heightOffset, relativeX, relativeY, null, false, oldZ);
        }

        private CarriedRoomUnit(
                RoomUnit roomUnit,
                RoomTile oldLocation,
                double oldZ,
                double heightOffset,
                int relativeX,
                int relativeY,
                RoomUnit liftAnchor,
                boolean stepping,
                double standingZ) {
            this.roomUnit = roomUnit;
            this.oldLocation = oldLocation;
            this.oldZ = oldZ;
            this.heightOffset = heightOffset;
            this.relativeX = relativeX;
            this.relativeY = relativeY;
            this.liftAnchor = liftAnchor;
            this.stepping = stepping;
            this.standingZ = standingZ;
        }
    }

    private static final class CarriedUnitMove {
        private final RoomUnit roomUnit;
        private final RoomTile oldLocation;
        private final double oldZ;
        private final RoomTile destinationTile;
        private final double newZ;
        /** The unit is in a walk step that ends on the destination: it keeps walking, at the new height. */
        private final boolean stepping;

        private CarriedUnitMove(
                RoomUnit roomUnit,
                RoomTile oldLocation,
                double oldZ,
                RoomTile destinationTile,
                double newZ,
                boolean stepping) {
            this.roomUnit = roomUnit;
            this.oldLocation = oldLocation;
            this.oldZ = oldZ;
            this.destinationTile = destinationTile;
            this.newZ = newZ;
            this.stepping = stepping;
        }
    }

    private static final class UserFollowEntry {
        private final int roomId;
        private final int stackItemId;
        private final int movingItemId;
        private Double zOverride;
        private WiredContext ctx;
        private long expiresAt;
        private long lastProcessedMoveTimestamp;

        private UserFollowEntry(int roomId, int stackItemId, int movingItemId, Double zOverride, WiredContext ctx) {
            this.roomId = roomId;
            this.stackItemId = stackItemId;
            this.movingItemId = movingItemId;
            this.zOverride = zOverride;
            this.ctx = ctx;
            this.touch();
        }

        private void markProcessed(long moveStatusTimestamp) {
            this.lastProcessedMoveTimestamp = moveStatusTimestamp;
            this.touch();
        }

        private void touch() {
            this.expiresAt = System.currentTimeMillis() + USER_FOLLOWER_TTL_MS;
        }
    }

    public static void cleanupRoomUnit(RoomUnit roomUnit) {
        if (roomUnit != null) {
            SUPPRESSED_STATUS_COMPOSER_UNTIL.remove(roomUnit);
            ACTIVE_USER_FOLLOWERS.remove(roomUnit);
        }
    }
}
