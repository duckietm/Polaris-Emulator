package polaris.hotel.items.interactions;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.Emulator;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomLayout;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUserRotation;
import polaris.threading.runnables.KickBallAction;

public abstract class InteractionPushable extends InteractionDefault {

    private KickBallAction currentThread;

    public InteractionPushable(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
        this.setExtradata("0");
    }

    public InteractionPushable(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
        this.setExtradata("0");
    }

    @Override
    public boolean canWalkOn(RoomUnit roomUnit, Room room, Object[] objects) {
        return true;
    }

    @Override
    public boolean isWalkable() {
        return true;
    }

    @Override
    public void onWalkOff(RoomUnit roomUnit, final Room room, Object[] objects) throws Exception {
        super.onWalkOff(roomUnit, room, objects);

        if (!(this.currentThread == null || this.currentThread.dead)) return;

        int velocity = this.getWalkOffVelocity(roomUnit, room);
        RoomUserRotation direction = this.getWalkOffDirection(roomUnit, room);
        this.onKick(room, roomUnit, velocity, direction);

        if (velocity > 0) {
            if (this.currentThread != null) this.currentThread.dead = true;

            this.currentThread = new KickBallAction(this, room, roomUnit, direction, velocity, false);
            Emulator.getThreading().run(this.currentThread, 0);
        }
    }

    @Override
    public void onClick(GameClient client, Room room, Object[] objects) throws Exception {
        super.onClick(client, room, objects);

        if (client == null) return;
        if (RoomLayout.tilesAdjecent(
                client.getUser().getRoomUnit().getCurrentLocation(),
                room.getLayout().getTile(this.getX(), this.getY()))) {
            int velocity = this.getTackleVelocity(client.getUser().getRoomUnit(), room);
            RoomUserRotation direction =
                    this.getWalkOnDirection(client.getUser().getRoomUnit(), room);
            this.onTackle(room, client.getUser().getRoomUnit(), velocity, direction);

            if (velocity > 0) {
                if (this.currentThread != null) this.currentThread.dead = true;

                this.currentThread =
                        new KickBallAction(this, room, client.getUser().getRoomUnit(), direction, velocity, false);
                Emulator.getThreading().run(this.currentThread, 0);
            }
        }
    }

    @Override
    public void onWalkOn(RoomUnit roomUnit, final Room room, Object[] objects) throws Exception {
        super.onWalkOn(roomUnit, room, objects);

        int velocity;
        boolean isDrag = false;
        RoomUserRotation direction;

        if ((this.getX() == roomUnit.getGoal().x && this.getY() == roomUnit.getGoal().y)
                || this.kicksWhenWalkedThrough()) // User clicked on the tile the ball is on, they want to kick it
        {
            velocity = this.getWalkOnVelocity(roomUnit, room);
            direction = this.getWalkOnDirection(roomUnit, room);
            this.onKick(room, roomUnit, velocity, direction);
        } else // User is walking past the ball, they want to drag it with them
        {
            velocity = this.getDragVelocity(roomUnit, room);
            direction = this.getDragDirection(roomUnit, room);
            this.onDrag(room, roomUnit, velocity, direction);
            isDrag = true;
        }

        if (velocity > 0) {
            if (this.currentThread != null) this.currentThread.dead = true;

            this.currentThread = new KickBallAction(this, room, roomUnit, direction, velocity, isDrag);
            Emulator.getThreading().run(this.currentThread, 0);
        }
    }

    /** Whether a unit walking through it on its way kicks it as well (and so bounces it), instead of dragging it. */
    protected boolean kicksWhenWalkedThrough() {
        return false;
    }

    public abstract int getWalkOnVelocity(RoomUnit roomUnit, Room room);

    public abstract RoomUserRotation getWalkOnDirection(RoomUnit roomUnit, Room room);

    public abstract int getWalkOffVelocity(RoomUnit roomUnit, Room room);

    public abstract RoomUserRotation getWalkOffDirection(RoomUnit roomUnit, Room room);

    public abstract int getDragVelocity(RoomUnit roomUnit, Room room);

    public abstract RoomUserRotation getDragDirection(RoomUnit roomUnit, Room room);

    public abstract int getTackleVelocity(RoomUnit roomUnit, Room room);

    public abstract RoomUserRotation getTackleDirection(RoomUnit roomUnit, Room room);

    public abstract int getNextRollDelay(
            int currentStep, int totalSteps); // The length in milliseconds when the ball should next roll

    public abstract RoomUserRotation getBounceDirection(
            Room room,
            RoomUserRotation currentDirection); // Returns the new direction to move the ball when the ball cannot move

    public abstract boolean validMove(Room room, RoomTile from, RoomTile to); // Checks if the next move is valid

    public abstract void onDrag(Room room, RoomUnit roomUnit, int velocity, RoomUserRotation direction);

    public abstract void onKick(Room room, RoomUnit roomUnit, int velocity, RoomUserRotation direction);

    public abstract void onTackle(Room room, RoomUnit roomUnit, int velocity, RoomUserRotation direction);

    public abstract void onMove(
            Room room,
            RoomTile from,
            RoomTile to,
            RoomUserRotation direction,
            RoomUnit kicker,
            int nextRoll,
            int currentStep,
            int totalSteps);

    public abstract void onBounce(
            Room room, RoomUserRotation oldDirection, RoomUserRotation newDirection, RoomUnit kicker);

    public abstract void onStop(Room room, RoomUnit kicker, int currentStep, int totalSteps);

    public abstract boolean canStillMove(
            Room room,
            RoomTile from,
            RoomTile to,
            RoomUserRotation direction,
            RoomUnit kicker,
            int nextRoll,
            int currentStep,
            int totalSteps);

    public boolean isMoving() {
        return this.currentThread != null && !this.currentThread.dead;
    }

    protected void initiateKick(Room room, RoomUnit kicker, int velocity, RoomUserRotation direction) {
        if (velocity <= 0) return;
        if (this.currentThread != null) this.currentThread.dead = true;
        this.currentThread = new KickBallAction(this, room, kicker, direction, velocity, false);
        Emulator.getThreading().run(this.currentThread, 0);
    }
}
