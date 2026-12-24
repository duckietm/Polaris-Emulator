package polaris.hotel.items.interactions.wired.effects;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
import polaris.Emulator;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredEffect;
import polaris.hotel.items.interactions.wired.WiredInputGuard;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.FurnitureMovementError;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomLayout;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomTileState;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitType;
import polaris.hotel.rooms.RoomUserRotation;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.WiredEffectType;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wired.core.WiredMoveCarryHelper;
import polaris.hotel.wired.core.WiredMovementPhysics;
import polaris.hotel.wired.core.WiredSimulation;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wired.migrate.WiredEvents;
import polaris.messages.ServerMessage;
import polaris.messages.incoming.wired.WiredSaveException;

/**
 * Wired effect: move to closest user
 * Confirmed as working exactly like User.com 03/05/2019 04:00
 *
 * @author Beny.
 */
public class WiredEffectMoveFurniTowards extends InteractionWiredEffect {
    public static final WiredEffectType type = WiredEffectType.CHASE;

    private Set<UserItem> items;

    private Map<Integer, RoomUserRotation> lastDirections;
    private int furniSource = WiredSourceUtil.SOURCE_TRIGGER;

    public WiredEffectMoveFurniTowards(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
        this.items = new CopyOnWriteArraySet<>();
        this.lastDirections = new LinkedHashMap<>();
    }

    public WiredEffectMoveFurniTowards(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
        this.items = new CopyOnWriteArraySet<>();
        this.lastDirections = new LinkedHashMap<>();
    }

    public List<RoomUserRotation> getAvailableDirections(UserItem item, Room room, WiredContext ctx) {
        List<RoomUserRotation> availableDirections = new ArrayList<>();
        RoomLayout layout = room.getLayout();

        if (layout == null) return availableDirections;

        RoomTile currentTile = layout.getTile(item.getX(), item.getY());
        if (currentTile == null) return availableDirections;

        RoomUserRotation[] rotations = new RoomUserRotation[] {
            RoomUserRotation.NORTH, RoomUserRotation.EAST, RoomUserRotation.SOUTH, RoomUserRotation.WEST
        };

        for (RoomUserRotation rot : rotations) {
            RoomTile tile = layout.getTileInFront(currentTile, rot.getValue());

            if (tile == null || tile.state == RoomTileState.BLOCKED || tile.state == RoomTileState.INVALID) continue;

            if (!layout.tileExists(tile.x, tile.y)) continue;

            if (WiredMoveCarryHelper.getMovementError(room, this, item, tile, item.getRotation(), ctx)
                    != FurnitureMovementError.NONE) continue;

            UserItem topItem = room.getTopItemAt(tile.x, tile.y);
            if (topItem != null && !topItem.getBaseItem().allowStack()) continue;

            if (tile.getAllowStack()) {
                availableDirections.add(rot);
            }
        }

        return availableDirections;
    }

    /**
     * Whether the chase sees the tile {@code between} tiles further on: it never looks at its own tiles (a user who
     * stands on the furni is ignored), and a 1x1 furni needs a clear line, tiles it could move onto. Users do not
     * block the line, and a furni it could stack on or a roller does not either.
     */
    boolean isInSight(
            Room room,
            UserItem item,
            RoomLayout layout,
            int x,
            int y,
            RoomUserRotation direction,
            int between,
            WiredContext ctx) {
        int width = item.getBaseItem().getWidth();
        int length = item.getBaseItem().getLength();
        RoomTile tile = layout.getTile((short) x, (short) y);
        if (tile == null) return false;
        Set<RoomTile> own =
                width == 1 && length == 1 ? null : layout.getTilesAt(tile, width, length, item.getRotation());

        for (int step = 0; step < between; step++) {
            tile = layout.getTileInFront(tile, direction.getValue());
            if (tile == null) return false;
            if (own == null && !this.couldStandOn(room, item, tile, ctx)) return false;
        }
        if (own == null) return true;
        RoomTile seen = layout.getTileInFront(tile, direction.getValue());
        return seen != null && !own.contains(seen);
    }

    private boolean couldStandOn(Room room, UserItem item, RoomTile tile, WiredContext ctx) {
        WiredMovementPhysics physics = WiredMoveCarryHelper.getUserMovementPhysics(room, this, ctx);
        return room.furnitureFitsAtWithPhysics(tile, item, item.getRotation(), false, physics)
                == FurnitureMovementError.NONE;
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();

        List<UserItem> effectiveItems = WiredSourceUtil.resolveItems(ctx, this.furniSource, this.items);
        if (this.furniSource == WiredSourceUtil.SOURCE_SELECTED) {
            Set<UserItem> toRemove = new HashSet<>();
            for (UserItem item : effectiveItems) {
                if (item != null
                        && Emulator.getGameEnvironment()
                                        .getRoomManager()
                                        .getRoom(this.getRoomId())
                                        .getUserItem(item.getId())
                                == null) {
                    toRemove.add(item);
                }
            }
            for (UserItem item : toRemove) {
                this.items.remove(item);
            }
        }

        for (UserItem item : effectiveItems) {

            if (item == null) continue;

            // direction the furni will move in
            RoomUserRotation moveDirection = null;
            RoomUserRotation lastDirection = lastDirections.get(item.getId());

            // 1. Check if any user is within 3 tiles from the item
            RoomUnit target = null; // closest found user
            RoomLayout layout = room.getLayout();
            boolean collided = false;

            if (layout == null) {
                break;
            }

            for (int i = 0; i < 3; i++) {
                if (target != null) break;

                RoomUserRotation[] rotations = new RoomUserRotation[] {
                    RoomUserRotation.NORTH, RoomUserRotation.EAST, RoomUserRotation.SOUTH, RoomUserRotation.WEST
                };

                // Every user at this distance in line; AIR breaks a tie at random.
                List<RoomUnit> ring = new ArrayList<>();

                for (RoomUserRotation rot : rotations) {
                    RoomTile startTile = layout.getTile(item.getX(), item.getY());

                    for (int ii = 0; ii <= i; ii++) {
                        if (startTile == null) break;

                        startTile = layout.getTileInFront(startTile, rot.getValue());
                    }

                    if (startTile != null
                            && layout.tileExists(startTile.x, startTile.y)
                            && this.isInSight(room, item, layout, item.getX(), item.getY(), rot, i, ctx)) {
                        for (RoomUnit unit : room.getRoomUnitsAt(startTile)) {
                            if (unit != null && unit.getRoomUnitType() == RoomUnitType.USER) {
                                ring.add(unit);
                            }
                        }
                    }
                }

                if (!ring.isEmpty()) {
                    target = ring.get(ThreadLocalRandom.current().nextInt(ring.size()));
                    if (i == 0) { // i = 0 means right next to it
                        collided = true;
                        // As in Habbo, the collision runs in the pass of this chase.
                        WiredManager.dispatchEffectTriggeredEvent(WiredEvents.botCollision(room, target, item));
                    }
                }
            }

            if (collided) continue;

            if (target != null) {
                if (target.getX() == item.getX()) {
                    if (item.getY() < target.getY()) moveDirection = RoomUserRotation.SOUTH;
                    else moveDirection = RoomUserRotation.NORTH;
                } else if (target.getY() == item.getY()) {
                    if (item.getX() < target.getX()) moveDirection = RoomUserRotation.EAST;
                    else moveDirection = RoomUserRotation.WEST;
                } else if (target.getX() - item.getX() > target.getY() - item.getY()) {
                    if (target.getX() - item.getX() > 0) moveDirection = RoomUserRotation.EAST;
                    else moveDirection = RoomUserRotation.WEST;
                } else {
                    if (target.getY() - item.getY() > 0) moveDirection = RoomUserRotation.SOUTH;
                    else moveDirection = RoomUserRotation.NORTH;
                }
            }

            // 2. Get a random direction
            /*
            getAvailableDirections:
                0 available - don't move
                1 available - move in that direction
                2 available - if lastdirection = null move in random possible direction
                              else if direction[0] = lastdirection opposite, move in direction[1]
                              else move in direction[0]
                3+ available - move in random direction, but never the opposite
             */

            List<RoomUserRotation> availableDirections = this.getAvailableDirections(item, room, ctx);

            if (moveDirection != null && !availableDirections.contains(moveDirection)) moveDirection = null;

            if (moveDirection == null) {
                if (availableDirections.size() == 0) {
                    continue;
                } else if (availableDirections.size() == 1) {
                    moveDirection = availableDirections.iterator().next();
                } else if (availableDirections.size() == 2) {
                    if (lastDirection == null) {
                        moveDirection =
                                availableDirections.get(Emulator.getRandom().nextInt(availableDirections.size()));
                    } else {
                        RoomUserRotation oppositeLast = lastDirection.getOpposite();

                        if (availableDirections.getFirst() == oppositeLast) {
                            moveDirection = availableDirections.get(1);
                        } else {
                            moveDirection = availableDirections.getFirst();
                        }
                    }
                } else {
                    if (lastDirection != null) {
                        RoomUserRotation opposite = lastDirection.getOpposite();
                        availableDirections.remove(opposite);
                    }
                    moveDirection = availableDirections.get(Emulator.getRandom().nextInt(availableDirections.size()));
                }
            }

            RoomTile oldLocation = room.getLayout().getTile(item.getX(), item.getY());
            if (oldLocation == null) continue;

            RoomTile newTile = room.getLayout().getTileInFront(oldLocation, moveDirection.getValue());

            if (newTile != null) {
                lastDirections.put(item.getId(), moveDirection);
                if (newTile.state != RoomTileState.INVALID
                        && newTile != oldLocation
                        && WiredMoveCarryHelper.getMovementError(room, this, item, newTile, item.getRotation(), ctx)
                                == FurnitureMovementError.NONE) {
                    if (WiredMoveCarryHelper.moveFurni(room, this, item, newTile, item.getRotation(), null, false, ctx)
                            == FurnitureMovementError.NONE) {}
                }
            }
        }
    }

    @Deprecated
    @Override
    public boolean execute(RoomUnit roomUnit, Room room, Object[] stuff) {
        return false;
    }

    @Override
    public boolean simulate(WiredContext ctx, WiredSimulation simulation) {
        Room room = ctx.room();
        RoomLayout layout = room.getLayout();
        if (layout == null) return true;

        List<UserItem> effectiveItems = WiredSourceUtil.resolveItems(ctx, this.furniSource, this.items);
        for (UserItem item : effectiveItems) {
            if (item == null) continue;

            WiredSimulation.SimulatedPosition currentPos = simulation.getItemPosition(item);
            RoomTile currentTile = layout.getTile(currentPos.x, currentPos.y);
            if (currentTile == null) continue;

            RoomUnit target = null;

            for (int i = 0; i < 3; i++) {
                if (target != null) break;

                RoomUserRotation[] rotations = new RoomUserRotation[] {
                    RoomUserRotation.NORTH, RoomUserRotation.EAST, RoomUserRotation.SOUTH, RoomUserRotation.WEST
                };

                for (RoomUserRotation rot : rotations) {
                    RoomTile startTile = currentTile;

                    for (int ii = 0; ii <= i; ii++) {
                        if (startTile == null) break;
                        startTile = layout.getTileInFront(startTile, rot.getValue());
                    }

                    if (startTile != null
                            && layout.tileExists(startTile.x, startTile.y)
                            && this.isInSight(room, item, layout, currentPos.x, currentPos.y, rot, i, ctx)) {
                        target = room.getRoomUnitsAt(startTile).stream()
                                .filter(unit -> unit != null && unit.getRoomUnitType() == RoomUnitType.USER)
                                .findFirst()
                                .orElse(null);
                        if (target != null) {
                            break;
                        }
                    }
                }
            }

            if (target != null) {
                RoomUserRotation moveDirection;

                if (target.getX() == currentPos.x) {
                    moveDirection = currentPos.y < target.getY() ? RoomUserRotation.SOUTH : RoomUserRotation.NORTH;
                } else if (target.getY() == currentPos.y) {
                    moveDirection = currentPos.x < target.getX() ? RoomUserRotation.EAST : RoomUserRotation.WEST;
                } else if (target.getX() - currentPos.x > target.getY() - currentPos.y) {
                    moveDirection = target.getX() - currentPos.x > 0 ? RoomUserRotation.EAST : RoomUserRotation.WEST;
                } else {
                    moveDirection = target.getY() - currentPos.y > 0 ? RoomUserRotation.SOUTH : RoomUserRotation.NORTH;
                }

                RoomTile newTile = layout.getTileInFront(currentTile, moveDirection.getValue());
                if (newTile != null && newTile.state != RoomTileState.INVALID) {
                    if (!simulation.isTileValidForItem(newTile.x, newTile.y, item)) {
                        return false;
                    }
                    if (!simulation.moveItem(item, newTile.x, newTile.y, currentPos.z, currentPos.rotation)) {
                        return false;
                    }
                }
            }
        }

        return true;
    }

    @Override
    public String getWiredData() {
        List<UserItem> itemsSnapshot = new ArrayList<>(this.items);
        return WiredManager.getGson()
                .toJson(new JsonData(
                        this.getDelay(),
                        itemsSnapshot.stream().map(UserItem::getId).collect(Collectors.toList()),
                        this.furniSource));
    }

    @Override
    public void loadWiredData(ResultSet set, Room room) throws SQLException {
        this.items = new CopyOnWriteArraySet<>();
        String wiredData = set.getString("wired_data");

        if (wiredData.startsWith("{")) {
            JsonData data = WiredManager.getGson().fromJson(wiredData, JsonData.class);
            this.setDelay(data.delay);
            this.furniSource = data.furniSource;

            for (Integer id : data.itemIds) {
                UserItem item = room.getUserItem(id);
                if (item != null) {
                    this.items.add(item);
                }
            }
            if (this.furniSource == WiredSourceUtil.SOURCE_TRIGGER && !this.items.isEmpty()) {
                this.furniSource = WiredSourceUtil.SOURCE_SELECTED;
            }
        } else {
            String[] wiredDataOld = wiredData.split("\t");

            if (wiredDataOld.length >= 1) {
                this.setDelay(Integer.parseInt(wiredDataOld[0]));
            }
            if (wiredDataOld.length == 2) {
                if (wiredDataOld[1].contains(";")) {
                    for (String s : wiredDataOld[1].split(";")) {
                        UserItem item = room.getUserItem(Integer.parseInt(s));

                        if (item != null) this.items.add(item);
                    }
                }
            }
            this.furniSource = this.items.isEmpty() ? WiredSourceUtil.SOURCE_TRIGGER : WiredSourceUtil.SOURCE_SELECTED;
        }
    }

    @Override
    public void onPickUp() {
        this.items.clear();
        this.furniSource = WiredSourceUtil.SOURCE_TRIGGER;
        this.setDelay(0);
    }

    @Override
    public WiredEffectType getType() {
        return type;
    }

    @Override
    public void serializeWiredData(ServerMessage message, Room room) {
        List<UserItem> itemsSnapshot = new ArrayList<>(this.items);
        Set<UserItem> items = new HashSet<>();

        for (UserItem item : itemsSnapshot) {
            if (item.getRoomId() != this.getRoomId()
                    || Emulator.getGameEnvironment()
                                    .getRoomManager()
                                    .getRoom(this.getRoomId())
                                    .getUserItem(item.getId())
                            == null) items.add(item);
        }

        for (UserItem item : items) {
            this.items.remove(item);
        }
        itemsSnapshot = new ArrayList<>(this.items);
        message.appendBoolean(false);
        message.appendInt(WiredManager.MAXIMUM_FURNI_SELECTION);
        message.appendInt(itemsSnapshot.size());
        for (UserItem item : itemsSnapshot) message.appendInt(item.getId());

        message.appendInt(this.getBaseItem().getSpriteId());
        message.appendInt(this.getId());
        message.appendString("");
        message.appendInt(0);
        message.appendInt(0);
        message.appendInt(this.getType().code);
        message.appendInt(this.getDelay());
        message.appendInt(0);
    }

    @Override
    public boolean saveData(WiredSettings settings, GameClient gameClient) throws WiredSaveException {
        // Official: no int params; the furni source is the official source slot.
        this.furniSource = settings.furniSource(0, WiredSourceUtil.SOURCE_TRIGGER);

        int itemsCount = settings.getFurniIds().length;

        if (itemsCount > Emulator.getConfig().getInt("hotel.wired.furni.selection.count")) {
            throw new WiredSaveException("Too many furni selected");
        }

        if (itemsCount > 0 && this.furniSource == WiredSourceUtil.SOURCE_TRIGGER) {
            this.furniSource = WiredSourceUtil.SOURCE_SELECTED;
        }

        List<UserItem> newItems = new ArrayList<>();

        if (this.furniSource == WiredSourceUtil.SOURCE_SELECTED) {
            for (int i = 0; i < itemsCount; i++) {
                int itemId = settings.getFurniIds()[i];
                UserItem it = Emulator.getGameEnvironment()
                        .getRoomManager()
                        .getRoom(this.getRoomId())
                        .getUserItem(itemId);

                if (it == null) throw new WiredSaveException(String.format("Item %s not found", itemId));

                newItems.add(it);
            }
        }

        int delay = settings.getDelay();

        if (delay > Emulator.getConfig().getInt("hotel.wired.max_delay", WiredInputGuard.DEFAULT_MAX_DELAY))
            throw new WiredSaveException("Delay too long");

        this.items.clear();
        if (this.furniSource == WiredSourceUtil.SOURCE_SELECTED) {
            this.items.addAll(newItems);
        }
        this.setDelay(delay);

        return true;
    }

    @Override
    protected long requiredCooldown() {
        return 495;
    }

    static class JsonData {
        int delay;
        List<Integer> itemIds;
        int furniSource;

        public JsonData(int delay, List<Integer> itemIds, int furniSource) {
            this.delay = delay;
            this.itemIds = itemIds;
            this.furniSource = furniSource;
        }
    }
}
