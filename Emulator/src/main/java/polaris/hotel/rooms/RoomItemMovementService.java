package polaris.hotel.rooms;

import java.util.HashSet;
import java.util.Set;
import org.apache.commons.math3.util.Pair;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionStackHelper;
import polaris.hotel.items.interactions.InteractionStackWalkHelper;
import polaris.hotel.items.interactions.InteractionTileWalkMagic;
import polaris.hotel.items.interactions.InteractionWiredCondition;
import polaris.hotel.items.interactions.InteractionWiredEffect;
import polaris.hotel.items.interactions.InteractionWiredExtra;
import polaris.hotel.items.interactions.InteractionWiredTrigger;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wired.core.WiredMoveCarryHelper;
import polaris.hotel.wired.core.WiredMovementPhysics;
import polaris.messages.outgoing.rooms.items.FloorItemOnRollerComposer;
import polaris.messages.outgoing.rooms.items.FloorItemUpdateComposer;
import polaris.plugin.Event;
import polaris.plugin.events.furniture.FurnitureBuildheightEvent;
import polaris.plugin.events.furniture.FurnitureMovedEvent;
import polaris.plugin.events.furniture.FurnitureRotatedEvent;

final class RoomItemMovementService {

    private static final Logger LOGGER = LoggerFactory.getLogger(RoomItemMovementService.class);

    private final Room room;
    private final RoomItemManager facade;
    private final RoomItemPlacementService placement;

    RoomItemMovementService(Room room, RoomItemManager facade, RoomItemPlacementService placement) {
        this.room = room;
        this.facade = facade;
        this.placement = placement;
    }

    public FurnitureMovementError furnitureFitsAtWithPhysics(
            RoomTile tile, UserItem item, int rotation, boolean checkForUnits, WiredMovementPhysics physics) {
        if (physics == null || !physics.isActive()) {
            return this.placement.furnitureFitsAt(tile, item, rotation, checkForUnits);
        }

        RoomLayout layout = this.room.getLayout();
        if (!layout.fitsOnMap(
                tile, item.getBaseItem().getWidth(), item.getBaseItem().getLength(), rotation)) {
            return FurnitureMovementError.INVALID_MOVE;
        }

        if (this.placement.isStackPlacementBypassItem(item)) {
            return FurnitureMovementError.NONE;
        }

        Set<RoomTile> occupiedTiles = layout.getTilesAt(
                tile, item.getBaseItem().getWidth(), item.getBaseItem().getLength(), rotation);
        for (RoomTile t : occupiedTiles) {
            if (t.state == RoomTileState.INVALID) {
                return FurnitureMovementError.INVALID_MOVE;
            }

            if (shouldCheckUnits(item, checkForUnits)) {
                FurnitureMovementError unitCollision = this.getPhysicsUnitCollision(t, physics);
                if (unitCollision != FurnitureMovementError.NONE) {
                    return unitCollision;
                }
            }
        }

        if (this.hasBlockingPhysicsFurni(occupiedTiles, item, physics)) {
            return FurnitureMovementError.CANT_STACK;
        }

        java.util.List<Pair<RoomTile, Set<UserItem>>> tileFurniList = new java.util.ArrayList<>();
        for (RoomTile t : occupiedTiles) {
            tileFurniList.add(Pair.create(t, this.getPhysicsItemsAt(t, item, physics)));

            UserItem topItem = this.getTopPhysicsItemAt(t.x, t.y, item, physics);
            if (topItem != null && !topItem.getBaseItem().allowStack() && !t.getAllowStack()) {
                return FurnitureMovementError.CANT_STACK;
            }
        }

        if (!item.canStackAt(this.room, tileFurniList)) {
            return FurnitureMovementError.CANT_STACK;
        }

        return FurnitureMovementError.NONE;
    }

    public FurnitureMovementError moveFurniTo(
            UserItem item,
            RoomTile tile,
            int rotation,
            double z,
            User actor,
            boolean sendUpdates,
            boolean checkForUnits) {
        if (item == null || tile == null) {
            return FurnitureMovementError.INVALID_MOVE;
        }

        RoomLayout layout = this.room.getLayout();
        RoomTile oldLocation = layout.getTile(item.getX(), item.getY());

        boolean pluginHelper = false;

        if (Emulator.getPluginManager().isRegistered(FurnitureMovedEvent.class, true)) {
            FurnitureMovedEvent event =
                    Emulator.getPluginManager().fireEvent(new FurnitureMovedEvent(item, actor, oldLocation, tile));

            if (event.isCancelled()) {
                return FurnitureMovementError.CANCEL_PLUGIN_MOVE;
            }

            pluginHelper = event.hasPluginHelper();
        }

        rotation %= 8;

        boolean magicTile = this.placement.isStackPlacementBypassItem(item);

        Set<RoomTile> occupiedTiles = layout.getTilesAt(
                tile, item.getBaseItem().getWidth(), item.getBaseItem().getLength(), rotation);

        Set<RoomTile> oldOccupiedTiles = layout.getTilesAt(
                layout.getTile(item.getX(), item.getY()),
                item.getBaseItem().getWidth(),
                item.getBaseItem().getLength(),
                item.getRotation());

        if (!pluginHelper) {
            FurnitureMovementError fits = this.placement.furnitureFitsAt(tile, item, rotation, checkForUnits, actor);
            if (fits != FurnitureMovementError.NONE) {
                return fits;
            }
        }

        // Height sanity checks, before the item is turned: a refused height used to leave it turned.
        if (z > RoomFurniHeightLimit.current()) {
            return FurnitureMovementError.CANT_STACK;
        }

        // Prevent furni going under the floor
        if (z < layout.getHeightAtSquare(tile.x, tile.y)) {
            return FurnitureMovementError.CANT_STACK;
        }

        int oldRotation = item.getRotation();

        if (oldRotation != rotation) {
            item.setRotation(rotation);

            if (Emulator.getPluginManager().isRegistered(FurnitureRotatedEvent.class, true)) {
                Event rotatedEvent = new FurnitureRotatedEvent(item, actor, oldRotation);
                Emulator.getPluginManager().fireEvent(rotatedEvent);

                if (rotatedEvent.isCancelled()) {
                    item.setRotation(oldRotation);
                    return FurnitureMovementError.CANCEL_PLUGIN_ROTATE;
                }
            }
        }

        z = RoomBuildHeight.apply(actor, layout, tile, z);

        // Plugin height override (match your NEW behavior: base + updatedHeight)
        if (Emulator.getPluginManager().isRegistered(FurnitureBuildheightEvent.class, true)) {
            FurnitureBuildheightEvent event =
                    Emulator.getPluginManager().fireEvent(new FurnitureBuildheightEvent(item, actor, 0.00, z));

            if (event.hasChangedHeight()) {
                z = layout.getHeightAtSquare(tile.x, tile.y) + event.getUpdatedHeight();
            }
        }

        this.applyBuildUnderpass(item, actor);
        item.setX(tile.x);
        item.setY(tile.y);
        item.setZ(z);

        if (this.placement.shouldPinStackHelperToFloor(item)) {
            item.setZ(tile.z);
            item.setExtradata("" + (item.getZ() * 100));
        } else if (item instanceof InteractionStackWalkHelper) {
            item.setZ(this.placement.resolveStackWalkHelperHeight(item, tile, occupiedTiles));
        }

        if (item.getZ() > RoomFurniHeightLimit.current()) {
            item.setZ(RoomFurniHeightLimit.current());
        }

        // Update wired spatial index + invalidate cache
        if (oldLocation != null) {
            this.updateWiredIndex(item, oldLocation);
        }

        // Update furniture
        this.finishMove(item, oldLocation, tile, rotation, sendUpdates, occupiedTiles, oldOccupiedTiles);

        return FurnitureMovementError.NONE;
    }

    public FurnitureMovementError moveFurniToWithPhysics(
            UserItem item,
            RoomTile tile,
            int rotation,
            double z,
            User actor,
            boolean sendUpdates,
            boolean checkForUnits,
            WiredMovementPhysics physics) {
        if (physics == null || !physics.isActive()) {
            return moveFurniTo(item, tile, rotation, z, actor, sendUpdates, checkForUnits);
        }

        if (item == null || tile == null) {
            return FurnitureMovementError.INVALID_MOVE;
        }

        RoomLayout layout = this.room.getLayout();
        RoomTile oldLocation = layout.getTile(item.getX(), item.getY());

        boolean pluginHelper = false;

        if (Emulator.getPluginManager().isRegistered(FurnitureMovedEvent.class, true)) {
            FurnitureMovedEvent event =
                    Emulator.getPluginManager().fireEvent(new FurnitureMovedEvent(item, actor, oldLocation, tile));

            if (event.isCancelled()) {
                return FurnitureMovementError.CANCEL_PLUGIN_MOVE;
            }

            pluginHelper = event.hasPluginHelper();
        }

        rotation %= 8;

        boolean magicTile = this.placement.isStackPlacementBypassItem(item);

        Set<RoomTile> occupiedTiles = layout.getTilesAt(
                tile, item.getBaseItem().getWidth(), item.getBaseItem().getLength(), rotation);

        Set<RoomTile> oldOccupiedTiles = layout.getTilesAt(
                layout.getTile(item.getX(), item.getY()),
                item.getBaseItem().getWidth(),
                item.getBaseItem().getLength(),
                item.getRotation());

        if (!pluginHelper) {
            FurnitureMovementError fits = furnitureFitsAtWithPhysics(tile, item, rotation, checkForUnits, physics);
            if (fits != FurnitureMovementError.NONE) {
                return fits;
            }
        }

        int oldRotation = item.getRotation();

        if (oldRotation != rotation) {
            item.setRotation(rotation);

            if (Emulator.getPluginManager().isRegistered(FurnitureRotatedEvent.class, true)) {
                Event rotatedEvent = new FurnitureRotatedEvent(item, actor, oldRotation);
                Emulator.getPluginManager().fireEvent(rotatedEvent);

                if (rotatedEvent.isCancelled()) {
                    item.setRotation(oldRotation);
                    return FurnitureMovementError.CANCEL_PLUGIN_ROTATE;
                }
            }
        }

        if (z > RoomFurniHeightLimit.current()) {
            return FurnitureMovementError.CANT_STACK;
        }

        if (z < layout.getHeightAtSquare(tile.x, tile.y)) {
            return FurnitureMovementError.CANT_STACK;
        }

        if (Emulator.getPluginManager().isRegistered(FurnitureBuildheightEvent.class, true)) {
            FurnitureBuildheightEvent event =
                    Emulator.getPluginManager().fireEvent(new FurnitureBuildheightEvent(item, actor, 0.00, z));

            if (event.hasChangedHeight()) {
                z = layout.getHeightAtSquare(tile.x, tile.y) + event.getUpdatedHeight();
            }
        }

        this.applyBuildUnderpass(item, actor);
        item.setX(tile.x);
        item.setY(tile.y);
        item.setZ(z);

        if (this.placement.shouldPinStackHelperToFloor(item)) {
            item.setZ(tile.z);
            item.setExtradata("" + (item.getZ() * 100));
        } else if (item instanceof InteractionStackWalkHelper) {
            item.setZ(this.placement.resolveStackWalkHelperHeight(item, tile, occupiedTiles));
        }

        if (item.getZ() > RoomFurniHeightLimit.current()) {
            item.setZ(RoomFurniHeightLimit.current());
        }

        if (oldLocation != null) {
            this.updateWiredIndex(item, oldLocation);
        }

        this.finishMove(item, oldLocation, tile, rotation, sendUpdates, occupiedTiles, oldOccupiedTiles);
        return FurnitureMovementError.NONE;
    }

    public FurnitureMovementError moveFurniTo(UserItem item, RoomTile tile, int rotation, User actor) {
        return moveFurniTo(item, tile, rotation, actor, true, true);
    }

    public FurnitureMovementError moveFurniTo(
            UserItem item, RoomTile tile, int rotation, User actor, boolean sendUpdates) {
        return moveFurniTo(item, tile, rotation, actor, sendUpdates, true);
    }

    public FurnitureMovementError moveFurniTo(
            UserItem item, RoomTile tile, int rotation, User actor, boolean sendUpdates, boolean checkForUnits) {
        RoomLayout layout = this.room.getLayout();
        RoomTile oldLocation = layout.getTile(item.getX(), item.getY());

        boolean pluginHelper = false;
        if (Emulator.getPluginManager().isRegistered(FurnitureMovedEvent.class, true)) {
            FurnitureMovedEvent event =
                    Emulator.getPluginManager().fireEvent(new FurnitureMovedEvent(item, actor, oldLocation, tile));
            if (event.isCancelled()) {
                return FurnitureMovementError.CANCEL_PLUGIN_MOVE;
            }
            pluginHelper = event.hasPluginHelper();
        }

        boolean magicTile = this.placement.isStackPlacementBypassItem(item);

        UserItem stackHelper = this.placement.findStackHeightHelperAt(tile, item);

        // A footprint that leaves the map was not refused here, and turning a furni on its own tile skipped every
        // tile check, so a rotation could cover a hole, an avatar or a tile past the edge.
        if (!pluginHelper
                && !layout.fitsOnMap(
                        tile, item.getBaseItem().getWidth(), item.getBaseItem().getLength(), rotation)) {
            return FurnitureMovementError.INVALID_MOVE;
        }

        // Check if can be placed at new position
        Set<RoomTile> occupiedTiles = layout.getTilesAt(
                tile, item.getBaseItem().getWidth(), item.getBaseItem().getLength(), rotation);

        Set<RoomTile> oldOccupiedTiles = layout.getTilesAt(
                layout.getTile(item.getX(), item.getY()), item.getBaseItem().getWidth(),
                item.getBaseItem().getLength(), item.getRotation());

        UserItem topItem = this.facade.getTopItemAt(occupiedTiles, null);

        if (stackHelper == null && !pluginHelper) {
            // Turning in place checks only the tiles the furni newly covers: the ones it already stands on keep
            // whoever is on them, as before.
            Set<RoomTile> checkedTiles = occupiedTiles;
            if (oldLocation == tile) {
                checkedTiles = new java.util.HashSet<>(occupiedTiles);
                checkedTiles.removeAll(oldOccupiedTiles);
            }
            if (!checkedTiles.isEmpty()) {
                for (RoomTile t : checkedTiles) {
                    UserItem tileTopItem = this.facade.getTopItemAt(t.x, t.y);
                    if (!magicTile
                            && ((tileTopItem != null && tileTopItem != item
                                    ? (t.state.equals(RoomTileState.INVALID)
                                            || !t.getAllowStack()
                                            || !tileTopItem.getBaseItem().allowStack())
                                    : this.room.calculateTileState(t, item).equals(RoomTileState.INVALID)))) {
                        return FurnitureMovementError.CANT_STACK;
                    }

                    if (!Emulator.getConfig().getBoolean("wired.place.under", false)
                            || (Emulator.getConfig().getBoolean("wired.place.under", false)
                                    && !item.isWalkable()
                                    && !item.getBaseItem().allowSit()
                                    && !item.getBaseItem().allowLay())) {
                        if (checkForUnits) {
                            if (!magicTile && RoomItemPlacementService.hasOtherUsersAt(this.room, t.x, t.y, actor)) {
                                return FurnitureMovementError.TILE_HAS_USERS;
                            }
                            if (!magicTile && this.room.hasBotsAt(t.x, t.y)) {
                                return FurnitureMovementError.TILE_HAS_BOTS;
                            }
                            if (!magicTile && this.room.hasPetsAt(t.x, t.y)) {
                                return FurnitureMovementError.TILE_HAS_PETS;
                            }
                        }
                    }
                }
            }

            java.util.List<Pair<RoomTile, Set<UserItem>>> tileFurniList = new java.util.ArrayList<>();
            for (RoomTile t : occupiedTiles) {
                tileFurniList.add(Pair.create(t, this.facade.getItemsAt(t)));
            }

            if (!magicTile && !item.canStackAt(this.room, tileFurniList)) {
                return FurnitureMovementError.CANT_STACK;
            }
        }

        int oldRotation = item.getRotation();

        if (oldRotation != rotation) {
            item.setRotation(rotation);
            if (Emulator.getPluginManager().isRegistered(FurnitureRotatedEvent.class, true)) {
                Event furnitureRotatedEvent = new FurnitureRotatedEvent(item, actor, oldRotation);
                Emulator.getPluginManager().fireEvent(furnitureRotatedEvent);

                if (furnitureRotatedEvent.isCancelled()) {
                    item.setRotation(oldRotation);
                    return FurnitureMovementError.CANCEL_PLUGIN_ROTATE;
                }
            }

            if ((stackHelper == null
                            && topItem != null
                            && topItem != item
                            && !topItem.getBaseItem().allowStack())
                    || (topItem != null
                            && topItem != item
                            && topItem.getZ() + Item.getCurrentHeight(topItem) + Item.getCurrentHeight(item)
                                    > Room.MAXIMUM_FURNI_HEIGHT)) {
                item.setRotation(oldRotation);
                return FurnitureMovementError.CANT_STACK;
            }
        }

        // Place at new position
        double height;

        if (stackHelper != null) {
            height = stackHelper.getZ();
        } else if (item instanceof InteractionStackWalkHelper) {
            height = this.placement.resolveStackWalkHelperHeight(item, tile, occupiedTiles);
        } else if (item == topItem) {
            height = item.getZ();
        } else if (magicTile) {
            if (topItem == null) {
                height = this.room.getStackHeight(tile.x, tile.y, false, item);
                for (RoomTile til : occupiedTiles) {
                    double sHeight = this.room.getStackHeight(til.x, til.y, false, item);
                    if (sHeight > height) {
                        height = sHeight;
                    }
                }
            } else {
                height = topItem.getZ() + topItem.getBaseItem().getHeight();
            }
        } else {
            height = this.room.getStackHeight(tile.x, tile.y, false, item);
            for (RoomTile til : occupiedTiles) {
                double sHeight = this.room.getStackHeight(til.x, til.y, false, item);
                if (sHeight > height) {
                    height = sHeight;
                }
            }
        }

        boolean cantStack = false;
        boolean pluginHeight = false;

        if (height > Room.MAXIMUM_FURNI_HEIGHT) {
            cantStack = true;
        }
        if (height < layout.getHeightAtSquare(tile.x, tile.y)) {
            cantStack = true;
        }

        if (Emulator.getPluginManager().isRegistered(FurnitureBuildheightEvent.class, true)) {
            FurnitureBuildheightEvent event =
                    Emulator.getPluginManager().fireEvent(new FurnitureBuildheightEvent(item, actor, 0.00, height));
            if (event.hasChangedHeight()) {
                height = layout.getHeightAtSquare(tile.x, tile.y) + event.getUpdatedHeight();
                pluginHeight = true;
            }
        }

        if (!pluginHeight && cantStack) {
            return FurnitureMovementError.CANT_STACK;
        }

        this.applyBuildUnderpass(item, actor);
        item.setX(tile.x);
        item.setY(tile.y);
        item.setZ(height);
        if (this.placement.shouldPinStackHelperToFloor(item)) {
            item.setZ(tile.z);
            item.setExtradata("" + item.getZ() * 100);
        }
        if (item.getZ() > Room.MAXIMUM_FURNI_HEIGHT) {
            item.setZ(Room.MAXIMUM_FURNI_HEIGHT);
        }

        // Update wired spatial index and invalidate cache when wired items are moved
        if (oldLocation != null) {
            this.updateWiredIndex(item, oldLocation);
        }

        // Update Furniture
        this.finishMove(item, oldLocation, tile, rotation, sendUpdates, occupiedTiles, oldOccupiedTiles);
        return FurnitureMovementError.NONE;
    }

    public FurnitureMovementError moveFurniToWithPhysics(
            UserItem item,
            RoomTile tile,
            int rotation,
            User actor,
            boolean sendUpdates,
            boolean checkForUnits,
            WiredMovementPhysics physics) {
        if (physics == null || !physics.isActive()) {
            return moveFurniTo(item, tile, rotation, actor, sendUpdates, checkForUnits);
        }

        RoomLayout layout = this.room.getLayout();
        RoomTile oldLocation = layout.getTile(item.getX(), item.getY());

        boolean pluginHelper = false;
        if (Emulator.getPluginManager().isRegistered(FurnitureMovedEvent.class, true)) {
            FurnitureMovedEvent event =
                    Emulator.getPluginManager().fireEvent(new FurnitureMovedEvent(item, actor, oldLocation, tile));
            if (event.isCancelled()) {
                return FurnitureMovementError.CANCEL_PLUGIN_MOVE;
            }
            pluginHelper = event.hasPluginHelper();
        }

        boolean magicTile = this.placement.isStackPlacementBypassItem(item);

        UserItem stackHelper = this.placement.findStackHeightHelperAt(tile, item);

        Set<RoomTile> occupiedTiles = layout.getTilesAt(
                tile, item.getBaseItem().getWidth(), item.getBaseItem().getLength(), rotation);

        UserItem topItem = this.getTopPhysicsItemAt(occupiedTiles, null, physics);

        if (stackHelper == null && !pluginHelper) {
            if (oldLocation != tile) {
                for (RoomTile t : occupiedTiles) {
                    UserItem tileTopItem = this.getTopPhysicsItemAt(t.x, t.y, item, physics);
                    if (!magicTile
                            && ((tileTopItem != null && tileTopItem != item
                                    ? (t.state.equals(RoomTileState.INVALID)
                                            || !t.getAllowStack()
                                            || !tileTopItem.getBaseItem().allowStack())
                                    : this.room.calculateTileState(t, item).equals(RoomTileState.INVALID)))) {
                        return FurnitureMovementError.CANT_STACK;
                    }

                    if (shouldCheckUnits(item, checkForUnits)) {
                        FurnitureMovementError unitCollision = this.getPhysicsUnitCollision(t, physics);
                        if (!magicTile && unitCollision != FurnitureMovementError.NONE) {
                            return unitCollision;
                        }
                    }
                }
            }

            if (this.hasBlockingPhysicsFurni(occupiedTiles, item, physics)) {
                return FurnitureMovementError.CANT_STACK;
            }

            java.util.List<Pair<RoomTile, Set<UserItem>>> tileFurniList = new java.util.ArrayList<>();
            for (RoomTile t : occupiedTiles) {
                tileFurniList.add(Pair.create(t, this.getPhysicsItemsAt(t, item, physics)));
            }

            if (!magicTile && !item.canStackAt(this.room, tileFurniList)) {
                return FurnitureMovementError.CANT_STACK;
            }
        }

        Set<RoomTile> oldOccupiedTiles = layout.getTilesAt(
                layout.getTile(item.getX(), item.getY()), item.getBaseItem().getWidth(),
                item.getBaseItem().getLength(), item.getRotation());

        int oldRotation = item.getRotation();

        if (oldRotation != rotation) {
            item.setRotation(rotation);
            if (Emulator.getPluginManager().isRegistered(FurnitureRotatedEvent.class, true)) {
                Event furnitureRotatedEvent = new FurnitureRotatedEvent(item, actor, oldRotation);
                Emulator.getPluginManager().fireEvent(furnitureRotatedEvent);

                if (furnitureRotatedEvent.isCancelled()) {
                    item.setRotation(oldRotation);
                    return FurnitureMovementError.CANCEL_PLUGIN_ROTATE;
                }
            }

            if ((stackHelper == null
                            && topItem != null
                            && topItem != item
                            && !topItem.getBaseItem().allowStack())
                    || (topItem != null
                            && topItem != item
                            && topItem.getZ() + Item.getCurrentHeight(topItem) + Item.getCurrentHeight(item)
                                    > Room.MAXIMUM_FURNI_HEIGHT)) {
                item.setRotation(oldRotation);
                return FurnitureMovementError.CANT_STACK;
            }
        }

        double height;

        if (stackHelper != null) {
            height = stackHelper.getZ();
        } else if (item instanceof InteractionStackWalkHelper) {
            height = this.placement.resolveStackWalkHelperHeight(item, tile, occupiedTiles);
        } else if (item == topItem) {
            height = item.getZ();
        } else if (magicTile) {
            if (topItem == null) {
                height = this.getPhysicsStackHeight(tile.x, tile.y, item, physics);
                for (RoomTile til : occupiedTiles) {
                    double sHeight = this.getPhysicsStackHeight(til.x, til.y, item, physics);
                    if (sHeight > height) {
                        height = sHeight;
                    }
                }
            } else {
                height = topItem.getZ() + topItem.getBaseItem().getHeight();
            }
        } else {
            height = this.getPhysicsStackHeight(tile.x, tile.y, item, physics);
            for (RoomTile til : occupiedTiles) {
                double sHeight = this.getPhysicsStackHeight(til.x, til.y, item, physics);
                if (sHeight > height) {
                    height = sHeight;
                }
            }
        }

        boolean cantStack = false;
        boolean pluginHeight = false;

        if (height > Room.MAXIMUM_FURNI_HEIGHT) {
            cantStack = true;
        }
        if (height < layout.getHeightAtSquare(tile.x, tile.y)) {
            cantStack = true;
        }

        if (Emulator.getPluginManager().isRegistered(FurnitureBuildheightEvent.class, true)) {
            FurnitureBuildheightEvent event =
                    Emulator.getPluginManager().fireEvent(new FurnitureBuildheightEvent(item, actor, 0.00, height));
            if (event.hasChangedHeight()) {
                height = layout.getHeightAtSquare(tile.x, tile.y) + event.getUpdatedHeight();
                pluginHeight = true;
            }
        }

        if (!pluginHeight && cantStack) {
            return FurnitureMovementError.CANT_STACK;
        }

        this.applyBuildUnderpass(item, actor);
        item.setX(tile.x);
        item.setY(tile.y);
        item.setZ(height);
        if (this.placement.shouldPinStackHelperToFloor(item)) {
            item.setZ(tile.z);
            item.setExtradata("" + item.getZ() * 100);
        }
        if (item.getZ() > Room.MAXIMUM_FURNI_HEIGHT) {
            item.setZ(Room.MAXIMUM_FURNI_HEIGHT);
        }

        if (oldLocation != null) {
            this.updateWiredIndex(item, oldLocation);
        }

        this.finishMove(item, oldLocation, tile, rotation, sendUpdates, occupiedTiles, oldOccupiedTiles);
        return FurnitureMovementError.NONE;
    }

    /** Re-files a moved wired box in the room's spatial index and drops the cached wiring of the room. */
    private void updateWiredIndex(UserItem item, RoomTile oldLocation) {
        if (item instanceof InteractionWiredTrigger) {
            this.room
                    .getRoomSpecialTypes()
                    .updateTriggerLocation((InteractionWiredTrigger) item, oldLocation.x, oldLocation.y);
            WiredManager.invalidateRoom(this.room);
        } else if (item instanceof InteractionWiredEffect) {
            this.room
                    .getRoomSpecialTypes()
                    .updateEffectLocation((InteractionWiredEffect) item, oldLocation.x, oldLocation.y);
            WiredManager.invalidateRoom(this.room);
        } else if (item instanceof InteractionWiredCondition) {
            this.room
                    .getRoomSpecialTypes()
                    .updateConditionLocation((InteractionWiredCondition) item, oldLocation.x, oldLocation.y);
            WiredManager.invalidateRoom(this.room);
        } else if (item instanceof InteractionWiredExtra) {
            this.room
                    .getRoomSpecialTypes()
                    .updateExtraLocation((InteractionWiredExtra) item, oldLocation.x, oldLocation.y);
            WiredManager.invalidateRoom(this.room);
            if (polaris.hotel.rooms.variables.DerivedVariableBoxes.shapesDerivedVariables(item)) {
                polaris.hotel.wired.core.WiredContextVariableSupport.broadcastDefinitions(this.room);
            }
        }
    }

    /**
     * What every accepted move does last: save and announce the item, refresh the tiles it left and took and the
     * users and bots on them, let users under it walk on it when wired.place.under is on, and report the change.
     */
    private void finishMove(
            UserItem item,
            RoomTile oldLocation,
            RoomTile tile,
            int rotation,
            boolean sendUpdates,
            Set<RoomTile> occupiedTiles,
            Set<RoomTile> oldOccupiedTiles) {
        RoomLayout layout = this.room.getLayout();

        item.onMove(this.room, oldLocation, tile);
        item.needsUpdate(true);
        Emulator.getThreading().run(item);

        // Inside a wired firing the update waits for the firing's end, so a furni moved several times is sent once.
        if (sendUpdates && !WiredMoveCarryHelper.deferObjectUpdate(this.room, item)) {
            this.room.sendComposer(new FloorItemUpdateComposer(item).compose());
        }

        // Update old & new tiles
        occupiedTiles.removeAll(oldOccupiedTiles);
        occupiedTiles.addAll(oldOccupiedTiles);
        this.room.updateTiles(occupiedTiles);

        // Update Habbos/Bots
        for (RoomTile t : occupiedTiles) {
            this.room.updateUsersAt(t.x, t.y, this.room.getUsersAt(t.x, t.y));
            this.room.updateBotsAt(t.x, t.y);
        }

        // Preserve your newer "place under" behavior if enabled
        if (Emulator.getConfig().getBoolean("wired.place.under", false)) {
            Set<RoomTile> newOccupiedTiles = layout.getTilesAt(
                    tile, item.getBaseItem().getWidth(), item.getBaseItem().getLength(), rotation);

            for (RoomTile t : newOccupiedTiles) {
                for (User h : this.room.getUsersAt(t.x, t.y)) {
                    try {
                        item.onWalkOn(h.getRoomUnit(), this.room, null);
                    } catch (Exception e) {
                        LOGGER.error("Walk-on of item ID ({}) failed after placing it under a user", item.getId(), e);
                    }
                }
            }
        }

        this.room.onFurnitureTopologyChanged(item, true);
    }

    public FurnitureMovementError slideFurniTo(UserItem item, RoomTile tile, int rotation) {
        boolean magicTile = this.placement.isStackPlacementBypassItem(item);

        RoomLayout layout = this.room.getLayout();

        // Check if can be placed at new position
        Set<RoomTile> occupiedTiles = layout.getTilesAt(
                tile, item.getBaseItem().getWidth(), item.getBaseItem().getLength(), rotation);

        java.util.List<Pair<RoomTile, Set<UserItem>>> tileFurniList = new java.util.ArrayList<>();
        for (RoomTile t : occupiedTiles) {
            tileFurniList.add(Pair.create(t, this.facade.getItemsAt(t)));
        }

        if (!magicTile && !item.canStackAt(this.room, tileFurniList)) {
            return FurnitureMovementError.CANT_STACK;
        }

        item.setRotation(rotation);

        // Place at new position
        if (this.placement.shouldPinStackHelperToFloor(item)) {
            item.setZ(tile.z);
            item.setExtradata("" + item.getZ() * 100);
        } else if (item instanceof InteractionStackWalkHelper) {
            item.setZ(this.placement.resolveStackWalkHelperHeight(item, tile, occupiedTiles));
        }
        if (item.getZ() > Room.MAXIMUM_FURNI_HEIGHT) {
            item.setZ(Room.MAXIMUM_FURNI_HEIGHT);
        }
        double offset = this.room.getStackHeight(tile.x, tile.y, false, item) - item.getZ();
        this.room.sendComposer(new FloorItemOnRollerComposer(item, null, tile, offset, this.room).compose());

        // Update Habbos at old position
        for (RoomTile t : occupiedTiles) {
            this.room.updateUsersAt(t.x, t.y);
            this.room.updateBotsAt(t.x, t.y);
        }
        this.room.onFurnitureTopologyChanged(item, true);
        return FurnitureMovementError.NONE;
    }

    /**
     * Moving an item while the actor's build-underpass mode is on marks it as
     * walk-underneath. Moves without the mode leave an existing flag untouched,
     * so adjusting the height of flagged furniture never silently clears it;
     * re-placing from the inventory is what resets the flag.
     */
    private void applyBuildUnderpass(UserItem item, User actor) {
        if (actor == null || actor.getRoomUnit() == null) {
            return;
        }

        if (actor.getRoomUnit().isBuildUnderpass()) {
            item.setAllowUnderpass(true);
        }
    }

    private boolean shouldCheckUnits(UserItem item, boolean checkForUnits) {
        if (!checkForUnits) {
            return false;
        }

        if (!Emulator.getConfig().getBoolean("wired.place.under", false)) {
            return true;
        }

        return !item.isWalkable()
                && !item.getBaseItem().allowSit()
                && !item.getBaseItem().allowLay();
    }

    private FurnitureMovementError getPhysicsUnitCollision(RoomTile tile, WiredMovementPhysics physics) {
        for (RoomUnit roomUnit : this.room.getRoomUnits(tile)) {
            if (roomUnit == null) {
                continue;
            }

            switch (roomUnit.getRoomUnitType()) {
                case BOT:
                    return FurnitureMovementError.TILE_HAS_BOTS;
                case PET:
                    return FurnitureMovementError.TILE_HAS_PETS;
                case USER:
                    if (physics == null || !physics.shouldIgnoreUser(roomUnit)) {
                        return FurnitureMovementError.TILE_HAS_USERS;
                    }
                    break;
                default:
                    return FurnitureMovementError.TILE_HAS_USERS;
            }
        }

        return FurnitureMovementError.NONE;
    }

    private boolean hasBlockingPhysicsFurni(
            Set<RoomTile> occupiedTiles, UserItem exclude, WiredMovementPhysics physics) {
        if (physics == null || !physics.hasBlockingFurni()) {
            return false;
        }

        for (RoomTile tile : occupiedTiles) {
            for (UserItem item : this.facade.getItemsAt(tile)) {
                if (item == null || item == exclude) {
                    continue;
                }

                if (physics.isBlockingFurni(item)) {
                    return true;
                }
            }
        }

        return false;
    }

    private Set<UserItem> getPhysicsItemsAt(RoomTile tile, UserItem exclude, WiredMovementPhysics physics) {
        Set<UserItem> items = new HashSet<>();

        for (UserItem item : this.facade.getItemsAt(tile)) {
            if (item == null || item == exclude) {
                continue;
            }

            if (physics != null && physics.shouldIgnoreFurni(item)) {
                continue;
            }

            items.add(item);
        }

        return items;
    }

    private UserItem getTopPhysicsItemAt(int x, int y, UserItem exclude, WiredMovementPhysics physics) {
        RoomTile tile = this.room.getLayout().getTile((short) x, (short) y);

        if (tile == null) {
            return null;
        }

        UserItem highestItem = null;

        for (UserItem item : this.getPhysicsItemsAt(tile, exclude, physics)) {
            if (highestItem != null
                    && highestItem.getZ() + Item.getCurrentHeight(highestItem)
                            > item.getZ() + Item.getCurrentHeight(item)) {
                continue;
            }

            highestItem = item;
        }

        return highestItem;
    }

    private UserItem getTopPhysicsItemAt(Set<RoomTile> tiles, UserItem exclude, WiredMovementPhysics physics) {
        UserItem highestItem = null;

        for (RoomTile tile : tiles) {
            if (tile == null) {
                continue;
            }

            UserItem topItem = this.getTopPhysicsItemAt(tile.x, tile.y, exclude, physics);
            if (topItem == null) {
                continue;
            }

            if (highestItem != null
                    && highestItem.getZ() + Item.getCurrentHeight(highestItem)
                            > topItem.getZ() + Item.getCurrentHeight(topItem)) {
                continue;
            }

            highestItem = topItem;
        }

        return highestItem;
    }

    private double getPhysicsStackHeight(short x, short y, UserItem exclude, WiredMovementPhysics physics) {
        RoomLayout layout = this.room.getLayout();

        if (x < 0 || y < 0 || layout == null) {
            return 0.0;
        }

        double height = layout.getHeightAtSquare(x, y);

        RoomTile tile = layout.getTile(x, y);
        if (tile == null) {
            return height;
        }

        double helperHeight = Double.NEGATIVE_INFINITY;
        for (UserItem item : this.getPhysicsItemsAt(tile, exclude, physics)) {
            if (item instanceof InteractionStackHelper
                    || item instanceof InteractionTileWalkMagic
                    || item instanceof InteractionStackWalkHelper) {
                helperHeight = Math.max(helperHeight, item.getZ());
            }
        }

        if (helperHeight != Double.NEGATIVE_INFINITY) {
            return helperHeight;
        }

        // Moving through furni only skips the blocking; the furni still lands on the whole stack.
        UserItem topItem = this.getTopPhysicsItemAt(x, y, exclude, null);
        if (topItem != null) {
            return landingHeight(
                    topItem.getZ(),
                    Item.getCurrentHeight(topItem),
                    topItem.getBaseItem().allowSit(),
                    physics != null && physics.shouldIgnoreFurni(topItem));
        }

        return height;
    }

    /** A seat is landed in, except one moved through, which is stacked onto like any other furni. */
    static double landingHeight(double topZ, double topHeight, boolean topIsSeat, boolean movedThrough) {
        return topZ + ((topIsSeat && !movedThrough) ? 0 : topHeight);
    }
}
