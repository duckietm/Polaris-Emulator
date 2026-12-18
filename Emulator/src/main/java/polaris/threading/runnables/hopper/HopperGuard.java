package polaris.threading.runnables.hopper;

import polaris.hotel.gameclients.GameClient;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;

/**
 * The hopper steps run seconds apart. A user who left the room (or logged off) in between was still moved onto the
 * hopper's tile and sent to another room, and a hopper picked up in between still sent its user away.
 */
final class HopperGuard {
    private HopperGuard() {}

    /**
     * The hopping user, or null when they are no longer in {@code room}. A user the hopper just sent into another room
     * counts as there while it loads: the room becomes current only once their client asks for it.
     */
    static User userIn(GameClient client, Room room) {
        if (client == null || room == null) return null;

        User user = client.getUser();

        if (user == null || user.getUserInfo() == null || user.getRoomUnit() == null) return null;

        boolean inRoom = user.getUserInfo().getCurrentRoom() == room
                || user.getUserInfo().getLoadingRoom() == room.getId();

        return inRoom ? user : null;
    }

    /** Whether the hopper still stands in {@code room}. */
    static boolean placed(UserItem hopper, Room room) {
        return hopper != null && room != null && room.getUserItem(hopper.getId()) == hopper;
    }

    /** Opens the hopper again, if it is still there. */
    static void abort(UserItem hopper, Room room) {
        if (!placed(hopper, room)) return;

        hopper.setExtradata("0");
        room.updateItem(hopper);
    }
}
