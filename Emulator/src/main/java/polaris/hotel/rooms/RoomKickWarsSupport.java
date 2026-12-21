package polaris.hotel.rooms;

import polaris.hotel.items.interactions.InteractionKickWarsControl;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.outgoing.rooms.RoomDataComposer;

/**
 * The room's Kick Wars switch ({@code conf_kickwars_enable}). While it is on, everybody in the room may kick
 * everybody else (the room's "who can kick: everyone" option), so a Kick Wars game needs no shared room rights. The
 * owner and users with {@code acc_unkickable} still cannot be kicked.
 */
public final class RoomKickWarsSupport {
    static final String CONTROLLER_INTERACTION = "conf_kickwars_enable";

    private RoomKickWarsSupport() {}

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

        if (item instanceof InteractionKickWarsControl) {
            return true;
        }

        if (item.getBaseItem().getInteractionType() == null) {
            return false;
        }

        String interactionName = item.getBaseItem().getInteractionType().getName();

        return interactionName != null && interactionName.equalsIgnoreCase(CONTROLLER_INTERACTION);
    }

    /**
     * The kick option the room acts on: "everyone" while Kick Wars is on, else the one saved in the room settings
     * (which the settings window keeps showing).
     */
    public static int effectiveKickOption(Room room) {
        if (room == null) {
            return 0;
        }

        return isActive(room)
                ? Math.max(room.getKickOption(), RoomRightsManager.MODERATION_EVERYONE)
                : room.getKickOption();
    }

    /**
     * Sends every user the room's data again, so their client learns who may kick now. A forward of the room the
     * user is in is how the server refreshes it (as after a staff pick).
     */
    public static void sendState(Room room) {
        if (room == null) {
            return;
        }

        for (User user : room.getUsers()) {
            if (user.getClient() != null) {
                user.getClient().sendResponse(new RoomDataComposer(room, user, true, false));
            }
        }
    }
}
