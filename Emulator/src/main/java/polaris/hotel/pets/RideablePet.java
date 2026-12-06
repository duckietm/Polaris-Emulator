package polaris.hotel.pets;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.Emulator;
import polaris.hotel.items.Item;
import polaris.hotel.users.User;

public class RideablePet extends Pet {

    private User rider;
    private boolean hasSaddle;
    private boolean anyoneCanRide;
    private int saddleItemId;
    private volatile HorseSaddle saddle;

    public RideablePet(ResultSet set) throws SQLException {
        super(set);
        this.rider = null;
    }

    public RideablePet(int type, int race, String color, String name, int userId) {
        super(type, race, color, name, userId);
        this.rider = null;
    }

    public boolean hasSaddle() {
        return this.hasSaddle;
    }

    public void hasSaddle(boolean hasSaddle) {
        this.hasSaddle = hasSaddle;
    }

    /** A saddled horse stays on its feet: it neither sits nor lies down (as in the original). */
    @Override
    public boolean canSitOrLie() {
        return !this.hasSaddle();
    }

    public boolean anyoneCanRide() {
        return this.anyoneCanRide;
    }

    public void setAnyoneCanRide(boolean anyoneCanRide) {
        this.anyoneCanRide = anyoneCanRide;
    }

    public User getRider() {
        return this.rider;
    }

    public synchronized void setRider(User rider) {
        this.rider = rider;
    }

    /**
     * Seats the rider when the horse is saddled and nobody is on it yet. Two players who walked up at the same time
     * both passed the free check made when they set off, and both sat on the same horse.
     */
    public synchronized boolean claimRider(User rider) {
        if (!this.hasSaddle() || this.getRider() != null) return false;

        this.setRider(rider);
        return true;
    }

    public int getSaddleItemId() {
        return saddleItemId;
    }

    public void setSaddleItemId(int saddleItemId) {
        this.saddleItemId = saddleItemId;
        this.saddle = null;
    }

    /** The saddle worn, by its furni definition: its figure part and the rider's effect. */
    public HorseSaddle saddle() {
        HorseSaddle current = this.saddle;
        if (current == null) {
            current = HorseSaddle.of(this.saddleItemId > 0 ? saddleDefinition(this.saddleItemId) : null);
            this.saddle = current;
        }
        return current;
    }

    private static Item saddleDefinition(int itemId) {
        return Emulator.getGameEnvironment().getItemManager().getItem(itemId);
    }
}
