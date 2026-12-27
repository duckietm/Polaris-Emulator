package polaris.hotel.items.interactions.pets;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.Emulator;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionDefault;
import polaris.hotel.pets.Pet;
import polaris.hotel.pets.PetTasks;
import polaris.hotel.pets.RideablePet;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitStatus;
import polaris.hotel.rooms.RoomUserRotation;
import polaris.messages.outgoing.rooms.users.RoomUserStatusComposer;
import polaris.threading.runnables.PetEatAction;

public class InteractionPetFood extends InteractionDefault {
    public InteractionPetFood(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public InteractionPetFood(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    /**
     * A toggle steps the state forward and wraps from the last one, so double-clicking an empty bowl filled it again:
     * endless food, and with it the feeding achievements and quest. Nothing is clicked on an empty bowl any more.
     */
    @Override
    public void onClick(GameClient client, Room room, Object[] objects) throws Exception {
        if (!this.hasPortionLeft()) return;

        super.onClick(client, room, objects);
    }

    @Override
    public void onWalkOn(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {
        super.onWalkOn(roomUnit, room, objects);

        if (this.getExtradata().length() == 0) this.setExtradata("0");

        // An empty bowl stays in the room, but nothing is eaten from it.
        if (!this.hasPortionLeft()) {
            return;
        }

        Pet pet = room.getPet(roomUnit);

        if (pet != null) {
            // Don't let ridden pets eat
            if (pet instanceof RideablePet rideablePet && rideablePet.getRider() != null) return;

            if (pet.getPetData().haveFoodItem(this)) {
                if (pet.levelHunger >= 35) {
                    pet.setTask(PetTasks.EAT);
                    pet.getRoomUnit().setGoalLocation(room.getLayout().getTile(this.getX(), this.getY()));
                    pet.getRoomUnit().setRotation(RoomUserRotation.values()[this.getRotation()]);
                    pet.getRoomUnit().clearStatus();
                    pet.getRoomUnit().removeStatus(RoomUnitStatus.MOVE);
                    pet.getRoomUnit().setStatus(RoomUnitStatus.EAT, "0");
                    room.sendComposer(new RoomUserStatusComposer(roomUnit).compose());
                    Emulator.getThreading().run(new PetEatAction(pet, this));
                }
            }
        }
    }

    /** The bite this food is at: its state, 0 when unset or unreadable. */
    public static int portionState(String extradata) {
        try {
            return Math.max(0, Integer.parseInt(extradata));
        } catch (NumberFormatException _) {
            return 0;
        }
    }

    /**
     * Whether a pet can still eat from food at {@code state}. The last state is the empty bowl: it stays in the room
     * and is never eaten from. Food the hotel gave one state or none holds a single portion.
     */
    public static boolean hasPortionLeft(int state, int stateCount) {
        return state < Math.max(1, stateCount - 1);
    }

    public boolean hasPortionLeft() {
        return hasPortionLeft(
                portionState(this.getExtradata()), this.getBaseItem().getStateCount());
    }

    @Override
    public boolean allowWiredResetState() {
        return false;
    }
}
