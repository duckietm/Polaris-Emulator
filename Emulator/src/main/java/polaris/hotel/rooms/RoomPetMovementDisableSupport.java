package polaris.hotel.rooms;

import polaris.hotel.items.interactions.InteractionPetMovementDisableControl;
import polaris.hotel.users.UserItem;

/**
 * The room's pet movement disabler ({@code conf_pet_movement_disable}). While it is on, pets stop wandering around the
 * room on their own; commands, wired and their needs (food, drink, nest, toys) still move them.
 */
public final class RoomPetMovementDisableSupport {
    static final String CONTROLLER_INTERACTION = "conf_pet_movement_disable";

    private RoomPetMovementDisableSupport() {}

    public static boolean isActive(Room room) {
        if (room == null) {
            return false;
        }

        for (UserItem item : room.getFloorItems()) {
            if (isActiveController(item)) {
                return true;
            }
        }

        return false;
    }

    public static boolean isActiveController(UserItem item) {
        return isControllerItem(item) && "1".equals(item.getExtradata());
    }

    public static boolean isControllerItem(UserItem item) {
        if (item == null || item.getBaseItem() == null) {
            return false;
        }

        if (item instanceof InteractionPetMovementDisableControl) {
            return true;
        }

        if (item.getBaseItem().getInteractionType() == null) {
            return false;
        }

        String interactionName = item.getBaseItem().getInteractionType().getName();

        return interactionName != null && interactionName.equalsIgnoreCase(CONTROLLER_INTERACTION);
    }
}
