package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.UserManager;

/**
 * Gives a user rights in a room, online or offline (a CMS game reward), as the room owner gives them: they may move,
 * place and pick up furni there. A user in the room sees it at once; the room's rights list updates for who has it
 * open.
 */
public class GiveRoomRights extends RCONMessage<GiveRoomRights.GiveRoomRightsJSON> {
    public GiveRoomRights() {
        super(GiveRoomRightsJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveRoomRightsJSON json) {
        String validationError = check(json);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        boolean online = environment.getUserManager().getUser(json.user_id) != null;
        if (!online && UserManager.getOfflineUserInfo(json.user_id) == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        Room room = environment.getRoomManager().loadRoom(json.room_id, true);
        if (room == null) {
            this.status = RCONMessage.ROOM_NOT_FOUND;
            this.message = "room not found";
            return;
        }

        if (room.getOwnerId() == json.user_id) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "user owns the room";
            return;
        }

        if (room.getRights().contains(json.user_id)) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "user already has rights";
            return;
        }

        room.giveRights(json.user_id);
        this.message = online ? "" : "offline";
    }

    /** Why the payload is refused, or null when the rights may be given. */
    static String check(GiveRoomRightsJSON json) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }

        return json.room_id > 0 ? null : "invalid room";
    }

    static class GiveRoomRightsJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        @Positive(message = "invalid room")
        public int room_id = -1;
    }
}
