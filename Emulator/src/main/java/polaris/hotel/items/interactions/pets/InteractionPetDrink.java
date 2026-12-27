package polaris.hotel.items.interactions.pets;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import polaris.Emulator;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionDefault;
import polaris.hotel.pets.Pet;
import polaris.hotel.pets.PetVocalsType;
import polaris.hotel.pets.RideablePet;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomLayout;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitStatus;
import polaris.hotel.rooms.RoomUserRotation;
import polaris.hotel.users.User;
import polaris.threading.runnables.PetClearPosture;
import polaris.threading.runnables.RoomUnitWalkToLocation;

public class InteractionPetDrink extends InteractionDefault {
    public InteractionPetDrink(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public InteractionPetDrink(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    public boolean canToggle(User user, Room room) {
        return RoomLayout.tilesAdjecent(
                room.getLayout().getTile(this.getX(), this.getY()),
                user.getRoomUnit().getCurrentLocation());
    }

    @Override
    public void onClick(GameClient client, Room room, Object[] objects) throws Exception {
        if (client == null) return;

        if (!this.canToggle(client.getUser(), room)) {
            RoomTile closestTile = null;
            for (RoomTile tile :
                    room.getLayout().getTilesAround(room.getLayout().getTile(this.getX(), this.getY()))) {
                if (tile.isWalkable()
                        && (closestTile == null
                                || closestTile.distance(
                                                client.getUser().getRoomUnit().getCurrentLocation())
                                        > tile.distance(
                                                client.getUser().getRoomUnit().getCurrentLocation()))) {
                    closestTile = tile;
                }
            }

            if (closestTile != null
                    && !closestTile.equals(client.getUser().getRoomUnit().getCurrentLocation())) {
                List<Runnable> onSuccess = new ArrayList<>();
                onSuccess.add(() -> this.refill(room));

                client.getUser().getRoomUnit().setGoalLocation(closestTile);
                Emulator.getThreading()
                        .run(new RoomUnitWalkToLocation(
                                client.getUser().getRoomUnit(), closestTile, room, onSuccess, new ArrayList<>()));
            }
        } else {
            this.refill(room);
        }
    }

    /** The state of the full bowl. A bowl the hotel gave one state or none holds a single portion. */
    public static int fullState(int stateCount) {
        return Math.max(1, stateCount - 1);
    }

    /** The water in the bowl: its state, as every official bowl draws it (0 is empty, the last state is full). */
    public static int waterLeft(String extradata) {
        try {
            return Math.max(0, Integer.parseInt(extradata));
        } catch (NumberFormatException _) {
            return 0;
        }
    }

    public boolean hasWaterLeft() {
        return waterLeft(this.getExtradata()) > 0;
    }

    private void refill(Room room) {
        int full = fullState(this.getBaseItem().getStateCount());

        this.change(room, full - waterLeft(this.getExtradata()));
    }

    @Override
    public void onWalkOn(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {
        super.onWalkOn(roomUnit, room, objects);

        if (this.getExtradata() == null || this.getExtradata().isEmpty()) this.setExtradata("0");

        if (!this.hasWaterLeft()) return;

        Pet pet = room.getPet(roomUnit);

        if (pet != null
                && !(pet instanceof RideablePet rideablePet && rideablePet.getRider() != null)
                && pet.getPetData().haveDrinkItem(this)
                && pet.levelThirst >= 35) {
            pet.clearPosture();
            pet.getRoomUnit().setGoalLocation(room.getLayout().getTile(this.getX(), this.getY()));
            pet.getRoomUnit().setRotation(RoomUserRotation.values()[this.getRotation()]);
            pet.getRoomUnit().clearStatus();
            pet.getRoomUnit()
                    .setStatus(
                            RoomUnitStatus.EAT,
                            pet.getRoomUnit().getCurrentLocation().getStackHeight() + "");
            pet.packetUpdate = true;

            // Say drinking vocal
            pet.say(pet.getPetData().randomVocal(PetVocalsType.DRINKING));

            // Faster drinking - 500ms instead of 1000ms
            Emulator.getThreading()
                    .run(
                            () -> {
                                pet.addThirst(-75);
                                this.change(room, -1);
                                pet.getRoomUnit().clearStatus();
                                Emulator.getThreading()
                                        .run(new PetClearPosture(pet, RoomUnitStatus.EAT, null, true), 0);
                                pet.packetUpdate = true;
                            },
                            500);

            AchievementManager.progressAchievement(
                    Emulator.getGameEnvironment().getUserManager().getUser(pet.getUserId()),
                    Emulator.getGameEnvironment().getAchievementManager().getAchievement("PetFeeding"),
                    75);
        }
    }

    @Override
    public boolean allowWiredResetState() {
        return false;
    }

    private void change(Room room, int amount) {
        int full = fullState(this.getBaseItem().getStateCount());
        int state = Math.clamp((long) waterLeft(this.getExtradata()) + amount, 0, full);

        this.setExtradata(state + "");
        this.needsUpdate(true);
        room.updateItemState(this);
    }
}
