package polaris.hotel.rooms;

import polaris.hotel.items.interactions.InteractionCameraDisableControl;
import polaris.hotel.users.UserItem;

/**
 * The room's camera disabler. While such a furni is switched on, AIR closes an open camera and refuses to take a
 * photo with {@code camera.alert.disabled_in_room} ({@code ConfigurationItemStates.cameraDisabled}); the server
 * refuses room photos taken there as well.
 */
public final class RoomCameraDisableSupport {
    static final String CONTROLLER_INTERACTION = "conf_camera_disable";

    private RoomCameraDisableSupport() {}

    public static boolean isCameraDisabled(Room room) {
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

        if (item instanceof InteractionCameraDisableControl) {
            return true;
        }

        if (item.getBaseItem().getInteractionType() == null) {
            return false;
        }

        String interactionName = item.getBaseItem().getInteractionType().getName();

        return interactionName != null && interactionName.equalsIgnoreCase(CONTROLLER_INTERACTION);
    }
}
