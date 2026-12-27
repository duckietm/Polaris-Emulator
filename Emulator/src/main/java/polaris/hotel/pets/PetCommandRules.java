package polaris.hotel.pets;

import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;

/** Who a pet listens to: every visitor, or with {@link #SETTING} on only its owner. */
public final class PetCommandRules {
    public static final String SETTING = "hotel.pets.commands.owner.only.enabled";

    private PetCommandRules() {}

    public static boolean ownerOnly() {
        ConfigurationManager configuration = WiredPlatform.configuration();
        return configuration != null && configuration.getBoolean(SETTING, false);
    }

    /** Whether this player may give the pet commands and open its training window. */
    public static boolean mayCommand(Pet pet, User user) {
        return pet.getUserId() == user.getUserInfo().getId() || !ownerOnly();
    }

    /** With {@link #SETTING} on, a pet that stands still turns to whoever says its name and nothing else. */
    public static void hearName(User user, String said) {
        Room room = user.getUserInfo().getCurrentRoom();
        if (room == null || user.getRoomUnit() == null || !ownerOnly()) return;

        for (Pet pet : room.getCurrentPets().values()) {
            RoomUnit unit = pet == null ? null : pet.getRoomUnit();
            if (unit == null || !pet.getName().equalsIgnoreCase(said) || unit.isWalking()) continue;
            if (pet instanceof RideablePet horse && horse.getRider() != null) continue;

            unit.lookAtPoint(user.getRoomUnit().getCurrentLocation());
            unit.statusUpdate(true);
        }
    }
}
