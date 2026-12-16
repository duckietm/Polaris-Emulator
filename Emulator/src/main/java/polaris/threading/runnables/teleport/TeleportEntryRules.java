package polaris.threading.runnables.teleport;

import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomManager;
import polaris.hotel.users.User;
import polaris.messages.outgoing.hotelview.HotelViewComposer;

/** Whether a teleport (a door, a tile or an arrow) may take a user into another room. */
public final class TeleportEntryRules {

    private TeleportEntryRules() {}

    /** Not banned there (unless they may enter any room), and the room has space or they may enter it full. */
    public static boolean mayEnter(User user, Room room) {
        boolean anyRoom =
                user.hasPermission(Permission.ACC_ANYROOMOWNER) || user.hasPermission(Permission.ACC_ENTERANYROOM);

        if (room.isBanned(user) && !anyRoom) {
            return false;
        }

        return room.getUserCount() < room.getUsersMax()
                || user.hasPermission(Permission.ACC_FULLROOMS)
                || room.hasRights(user);
    }

    /** Whether the entry a teleport asked for went through: the room is loading for the user, or they are in it. */
    public static boolean entered(User user, Room target) {
        return user.getUserInfo().getLoadingRoom() == target.getId()
                || target.getUser(user.getUserInfo().getId()) != null;
    }

    /**
     * The target room turned the user away after they had left their old room (the owner's block, the raid guard,
     * places held for queued visitors, a doorbell or password). They used to keep the old room as their current
     * room while no longer in it, so chat, wired and furni packets still worked there: they leave it for good now.
     */
    public static void leaveAfterRefusal(User user, Room oldRoom, RoomManager roomManager) {
        if (oldRoom == null || user.getUserInfo().getCurrentRoom() != oldRoom) return;

        roomManager.logExit(user);
        user.getUserInfo().setCurrentRoom(null);
        roomManager.admitNextQueuedUser(oldRoom);

        if (user.getClient() != null) user.getClient().sendResponse(new HotelViewComposer());
        if (user.getMessenger() != null) user.getMessenger().connectionChanged(user, user.isOnline(), false);
    }
}
