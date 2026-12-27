package polaris.hotel.items.interactions;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import polaris.Emulator;
import polaris.WiredPlatform;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.CrackableReward;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemManager;
import polaris.hotel.rooms.BuildersClubRoomSupport;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.users.UserGender;
import polaris.hotel.users.UserItem;
import polaris.messages.ServerMessage;
import polaris.threading.ThreadPooling;
import polaris.threading.runnables.CrackableExplode;
import polaris.threading.runnables.RoomUnitWalkToLocation;

public class InteractionCrackable extends UserItem {
    private final Object lock = new Object();
    public boolean cracked = false;
    protected int ticks = 0;

    public InteractionCrackable(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public InteractionCrackable(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    public void serializeExtradata(ServerMessage serverMessage) {
        if (this.getExtradata().length() == 0) this.setExtradata("0");

        serverMessage.appendInt(7 + (this.isLimited() ? 256 : 0));

        serverMessage.appendString(Emulator.getGameEnvironment()
                        .getItemManager()
                        .calculateCrackState(
                                Integer.parseInt(this.getExtradata()),
                                Emulator.getGameEnvironment()
                                        .getItemManager()
                                        .getCrackableCount(this.getBaseItem().getId()),
                                this.getBaseItem())
                + "");
        serverMessage.appendInt(Integer.valueOf(this.getExtradata()));
        serverMessage.appendInt(Emulator.getGameEnvironment()
                .getItemManager()
                .getCrackableCount(this.getBaseItem().getId()));

        super.serializeExtradata(serverMessage);
    }

    @Override
    public boolean canWalkOn(RoomUnit roomUnit, Room room, Object[] objects) {
        return true;
    }

    @Override
    public boolean isWalkable() {
        return false;
    }

    @Override
    public void onClick(GameClient client, Room room, Object[] objects) throws Exception {
        if (client == null) {
            return;
        }

        super.onClick(client, room, objects);
        this.crack(client, room);
    }

    /**
     * Cracks once beside it; from further away the user walks to the free tile beside it nearest to them and it
     * cracks when they arrive. They used to be sent to the tile behind it (the far side) and had to click again.
     */
    private void crack(GameClient client, Room room) {
        synchronized (this.lock) {
            if (this.getRoomId() == 0) return;

            if (this.cracked) return;

            RoomUnit unit = client.getUser().getRoomUnit();
            RoomTile itemTile = room.getLayout().getTile(this.getX(), this.getY());

            if (this.userRequiredToBeAdjacent()
                    && itemTile != null
                    && unit.getCurrentLocation().distance(itemTile) > 1.5) {
                RoomTile beside = nearestFreeTile(room.getLayout().getTilesAround(itemTile), unit.getCurrentLocation());
                if (beside == null) return;

                unit.setGoalLocation(beside);
                threading().run(new RoomUnitWalkToLocation(unit, beside, room, () -> this.crack(client, room), null));
                return;
            }

            if (this.getExtradata().length() == 0) this.setExtradata("0");

            if (this.getBaseItem().getEffectF() > 0)
                if (client.getUser().getUserInfo().getGender().equals(UserGender.F)
                        && this.getBaseItem().getEffectF()
                                == client.getUser().getRoomUnit().getEffectId()) return;

            if (this.getBaseItem().getEffectM() > 0)
                if (client.getUser().getUserInfo().getGender().equals(UserGender.M)
                        && this.getBaseItem().getEffectM()
                                == client.getUser().getRoomUnit().getEffectId()) return;

            this.onTick(client.getUser(), room);
        }
    }

    /** The walkable tile among {@code around} nearest to {@code from}, or null when none is free. */
    static RoomTile nearestFreeTile(List<RoomTile> around, RoomTile from) {
        RoomTile nearest = null;

        for (RoomTile tile : around) {
            if (tile == null || !tile.isWalkable()) continue;
            if (nearest == null || tile.distance(from) < nearest.distance(from)) nearest = tile;
        }

        return nearest;
    }

    private static ThreadPooling threading() {
        return Emulator.getThreading();
    }

    public void onTick(User user, Room room) {
        if (this.cracked) return;

        // A temporary copy placed by the "place furni" wired has no database row and no
        // owner: cracking one handed out the reward furni and, on the way, the HC or
        // Builders Club subscription below.
        if (this.isTemporary()) return;
        // A rented crackable is not the renter's to crack, and a Builders Club one was never paid for.
        if (this.hasRentPeriod() || BuildersClubRoomSupport.isTrackedItem(this.getId())) return;

        if (this.allowAnyone() || this.getUserId() == user.getUserInfo().getId()) {
            CrackableReward rewardData = Emulator.getGameEnvironment()
                    .getItemManager()
                    .getCrackableData(this.getBaseItem().getId());

            if (rewardData != null) {
                if (rewardData.requiredEffect > 0 && user.getRoomUnit().getEffectId() != rewardData.requiredEffect)
                    return;

                if (this.ticks < 1) {
                    // If there are no ticks (for example because the room has been reloaded), check the current
                    // extradata of the item and update the ticks.
                    this.ticks = Integer.parseInt(this.getExtradata());
                }
                this.ticks++;
                this.setExtradata("" + (this.ticks));
                this.needsUpdate(true);
                room.updateItem(this);

                if (!rewardData.achievementTick.isEmpty()) {
                    AchievementManager.progressAchievement(
                            user,
                            Emulator.getGameEnvironment()
                                    .getAchievementManager()
                                    .getAchievement(rewardData.achievementTick));
                }
                if (!this.cracked
                        && this.ticks
                                == Emulator.getGameEnvironment()
                                        .getItemManager()
                                        .getCrackableCount(this.getBaseItem().getId())) {
                    this.cracked = true;
                    threading()
                            .run(
                                    new CrackableExplode(
                                            room, this, user, !this.placeInRoom(), this.getX(), this.getY()),
                                    1500);

                    if (!rewardData.achievementCracked.isEmpty()) {
                        AchievementManager.progressAchievement(
                                user,
                                Emulator.getGameEnvironment()
                                        .getAchievementManager()
                                        .getAchievement(rewardData.achievementCracked));
                    }

                    // The HC or Builders Club subscription comes with the reward in CrackableExplode, once the box
                    // is really used up: given here, a box picked up in the 1.5 s before that kept both.
                }
            }
        }
    }

    /** Opens the box at once into one of its prizes, engraved with {@code text}; for a mystery trophy. */
    public void openWithInscription(User user, Room room, String text) {
        synchronized (this.lock) {
            if (this.cracked || this.isTemporary() || this.getRoomId() == 0) return;
            if (this.hasRentPeriod() || BuildersClubRoomSupport.isTrackedItem(this.getId())) return;

            ItemManager items = WiredPlatform.gameEnvironment().getItemManager();
            if (items.getCrackableData(this.getBaseItem().getId()) == null) return;

            this.cracked = true;
        }

        threading().run(new CrackableExplode(room, this, user, !this.placeInRoom(), this.getX(), this.getY(), text));
    }

    @Override
    public void onWalk(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {}

    @Override
    public void onWalkOn(RoomUnit client, Room room, Object[] objects) throws Exception {}

    @Override
    public void onWalkOff(RoomUnit client, Room room, Object[] objects) throws Exception {}

    public boolean allowAnyone() {
        return false;
    }

    protected boolean placeInRoom() {
        return true;
    }

    public boolean resetable() {
        return false;
    }

    public boolean userRequiredToBeAdjacent() {
        return true;
    }

    public void reset(Room room) {
        this.cracked = false;
        this.ticks = 0;
        this.setExtradata("0");
        room.updateItem(this);
    }

    @Override
    public boolean isUsable() {
        return false;
    }
}
