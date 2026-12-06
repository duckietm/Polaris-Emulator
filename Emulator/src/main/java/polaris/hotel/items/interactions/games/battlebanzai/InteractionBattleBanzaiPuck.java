package polaris.hotel.items.interactions.games.battlebanzai;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionPushable;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomTileState;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUserRotation;
import polaris.hotel.users.UserItem;

public class InteractionBattleBanzaiPuck extends InteractionPushable {
    public InteractionBattleBanzaiPuck(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public InteractionBattleBanzaiPuck(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    /** Tiles a kick rolls the puck (5, 4, 5 seen on the official client; 5 taken). */
    static final int KICK_TILES = 5;

    /** Time between two of its steps, even (100-170 ms seen). */
    static final int STEP_MS = 150;

    @Override
    public int getWalkOnVelocity(RoomUnit roomUnit, Room room) {
        return KICK_TILES;
    }

    @Override
    public RoomUserRotation getWalkOnDirection(RoomUnit roomUnit, Room room) {
        return roomUnit.getBodyRotation();
    }

    @Override
    public int getWalkOffVelocity(RoomUnit roomUnit, Room room) {
        return 0;
    }

    @Override
    public RoomUserRotation getWalkOffDirection(RoomUnit roomUnit, Room room) {
        return roomUnit.getBodyRotation();
    }

    /** A player walking onto it on their way kicks it on as well, as in Habbo; there is no dragging it. */
    @Override
    protected boolean kicksWhenWalkedThrough() {
        return true;
    }

    @Override
    public int getDragVelocity(RoomUnit roomUnit, Room room) {
        return KICK_TILES;
    }

    @Override
    public RoomUserRotation getDragDirection(RoomUnit roomUnit, Room room) {
        return roomUnit.getBodyRotation();
    }

    @Override
    public int getTackleVelocity(RoomUnit roomUnit, Room room) {
        return KICK_TILES;
    }

    @Override
    public RoomUserRotation getTackleDirection(RoomUnit roomUnit, Room room) {
        return roomUnit.getBodyRotation();
    }

    @Override
    public int getNextRollDelay(int currentStep, int totalSteps) {
        return STEP_MS;
    }

    @Override
    public RoomUserRotation getBounceDirection(Room room, RoomUserRotation currentDirection) {
        switch (currentDirection) {
            default:
            case NORTH:
                return RoomUserRotation.SOUTH;

            case NORTH_EAST:
                if (this.validMove(
                        room,
                        room.getLayout().getTile(this.getX(), this.getY()),
                        room.getLayout()
                                .getTileInFront(
                                        room.getLayout().getTile(this.getX(), this.getY()),
                                        RoomUserRotation.NORTH_WEST.getValue()))) return RoomUserRotation.NORTH_WEST;
                else if (this.validMove(
                        room,
                        room.getLayout().getTile(this.getX(), this.getY()),
                        room.getLayout()
                                .getTileInFront(
                                        room.getLayout().getTile(this.getX(), this.getY()),
                                        RoomUserRotation.SOUTH_EAST.getValue()))) return RoomUserRotation.SOUTH_EAST;
                else return RoomUserRotation.SOUTH_WEST;

            case EAST:
                return RoomUserRotation.WEST;

            case SOUTH_EAST:
                if (this.validMove(
                        room,
                        room.getLayout().getTile(this.getX(), this.getY()),
                        room.getLayout()
                                .getTileInFront(
                                        room.getLayout().getTile(this.getX(), this.getY()),
                                        RoomUserRotation.SOUTH_WEST.getValue()))) return RoomUserRotation.SOUTH_WEST;
                else if (this.validMove(
                        room,
                        room.getLayout().getTile(this.getX(), this.getY()),
                        room.getLayout()
                                .getTileInFront(
                                        room.getLayout().getTile(this.getX(), this.getY()),
                                        RoomUserRotation.NORTH_EAST.getValue()))) return RoomUserRotation.NORTH_EAST;
                else return RoomUserRotation.NORTH_WEST;

            case SOUTH:
                return RoomUserRotation.NORTH;

            case SOUTH_WEST:
                if (this.validMove(
                        room,
                        room.getLayout().getTile(this.getX(), this.getY()),
                        room.getLayout()
                                .getTileInFront(
                                        room.getLayout().getTile(this.getX(), this.getY()),
                                        RoomUserRotation.SOUTH_EAST.getValue()))) return RoomUserRotation.SOUTH_EAST;
                else if (this.validMove(
                        room,
                        room.getLayout().getTile(this.getX(), this.getY()),
                        room.getLayout()
                                .getTileInFront(
                                        room.getLayout().getTile(this.getX(), this.getY()),
                                        RoomUserRotation.NORTH_WEST.getValue()))) return RoomUserRotation.NORTH_WEST;
                else return RoomUserRotation.NORTH_EAST;

            case WEST:
                return RoomUserRotation.EAST;

            case NORTH_WEST:
                if (this.validMove(
                        room,
                        room.getLayout().getTile(this.getX(), this.getY()),
                        room.getLayout()
                                .getTileInFront(
                                        room.getLayout().getTile(this.getX(), this.getY()),
                                        RoomUserRotation.NORTH_EAST.getValue()))) return RoomUserRotation.NORTH_EAST;
                else if (this.validMove(
                        room,
                        room.getLayout().getTile(this.getX(), this.getY()),
                        room.getLayout()
                                .getTileInFront(
                                        room.getLayout().getTile(this.getX(), this.getY()),
                                        RoomUserRotation.SOUTH_WEST.getValue()))) return RoomUserRotation.SOUTH_WEST;
                else return RoomUserRotation.SOUTH_EAST;
        }
    }

    @Override
    public void onClick(GameClient client, Room room, Object[] objects) throws Exception {
        super.onClick(client, room, objects);
    }

    @Override
    public boolean validMove(Room room, RoomTile from, RoomTile to) {
        if (to == null) return false;
        UserItem topItem = room.getTopItemAt(to.x, to.y, this);
        return !(!room.getLayout().tileWalkable(to.x, to.y)
                || (topItem != null
                        && (!topItem.getBaseItem().allowStack()
                                || topItem.getBaseItem().allowSit()
                                || topItem.getBaseItem().allowLay())));

        // return !(!room.getLayout().tileWalkable(to.x, to.y) || (topItem != null &&
        // (!topItem.getBaseItem().setAllowStack() || topItem.getBaseItem().allowSit() ||
        // topItem.getBaseItem().allowLay())));
    }

    @Override
    public void onDrag(Room room, RoomUnit roomUnit, int velocity, RoomUserRotation direction) {}

    @Override
    public void onKick(Room room, RoomUnit roomUnit, int velocity, RoomUserRotation direction) {}

    @Override
    public void onTackle(Room room, RoomUnit roomUnit, int velocity, RoomUserRotation direction) {}

    @Override
    public void onMove(
            Room room,
            RoomTile from,
            RoomTile to,
            RoomUserRotation direction,
            RoomUnit kicker,
            int nextRoll,
            int currentStep,
            int totalSteps) {
        // Each Banzai tile it lands on is one step of the kicker's team; the puck itself keeps its state. It used to
        // fire the walk-on of whatever furni topped the tile (a teleporter, a switch...) for the kicker, and paint the
        // puck in the team's colour.
        InteractionBattleBanzaiTile tile = banzaiTileAt(room, to);

        if (tile != null) tile.markFor(room.getUser(kicker), room);
    }

    /** The Banzai tile on {@code tile}, or null. */
    static InteractionBattleBanzaiTile banzaiTileAt(Room room, RoomTile tile) {
        if (room == null || tile == null) return null;

        for (UserItem item : room.getItemsAt(tile)) {
            if (item instanceof InteractionBattleBanzaiTile banzaiTile) return banzaiTile;
        }

        return null;
    }

    @Override
    public void onBounce(Room room, RoomUserRotation oldDirection, RoomUserRotation newDirection, RoomUnit kicker) {}

    @Override
    public void onStop(Room room, RoomUnit kicker, int currentStep, int totalSteps) {}

    @Override
    public boolean canStillMove(
            Room room,
            RoomTile from,
            RoomTile to,
            RoomUserRotation direction,
            RoomUnit kicker,
            int nextRoll,
            int currentStep,
            int totalSteps) {
        return to.state == RoomTileState.OPEN && to.isWalkable();
    }
}
