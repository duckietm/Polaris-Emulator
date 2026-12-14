package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import java.sql.Connection;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.permissions.RankLimits;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomCopier;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserItem;
import polaris.hotel.users.UserManager;
import polaris.messages.outgoing.navigator.CanCreateRoomComposer;

/**
 * Gives a user their own copy of a template room, online or offline (a CMS game reward): its settings, furni, wired,
 * floor plan and bots, as {@code :copyroom} copies them ({@link RoomCopier}; limited furni stay behind). Online and
 * offline users are held to their room limit, as when buying a room bundle.
 */
public class GiveRoom extends RCONMessage<GiveRoom.GiveRoomJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveRoom.class);

    public GiveRoom() {
        super(GiveRoomJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveRoomJSON json) {
        String validationError = check(json);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        User user = environment.getUserManager().getUser(json.user_id);
        UserInfo info = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id);
        if (info == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        Room template = environment.getRoomManager().loadRoom(json.room_id, true);
        if (template == null) {
            this.status = RCONMessage.ROOM_NOT_FOUND;
            this.message = "room not found";
            return;
        }

        if (user != null) {
            int count = environment.getRoomManager().countRoomsForUser(user);
            int max = RankLimits.rooms(user);
            if (count >= max) {
                if (user.getClient() != null) user.getClient().sendResponse(new CanCreateRoomComposer(count, max));
                this.status = RCONMessage.STATUS_ERROR;
                this.message = "room limit reached";
                return;
            }
        } else {
            try {
                if (RconRoomLimit.offlineLimitReached(info)) {
                    this.status = RCONMessage.STATUS_ERROR;
                    this.message = "room limit reached";
                    return;
                }
            } catch (SQLException | RuntimeException e) {
                LOGGER.error("Could not read the room limit of user {} over RCON", info.getId(), e);
                this.status = RCONMessage.SYSTEM_ERROR;
                this.message = "failed to give room";
                return;
            }
        }

        // The copy reads the stored room: what is still only in memory is written first.
        template.save();
        for (UserItem item : template.getFloorItems()) item.run();
        for (UserItem item : template.getWallItems()) item.run();

        RoomCopier.Result result;
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            result = copy(connection, template.getId(), info.getId(), info.getUsername());
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Room {} could not be given to user {} over RCON", json.room_id, info.getId(), e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give room";
            return;
        }

        if (result == null) {
            this.status = RCONMessage.ROOM_NOT_FOUND;
            this.message = "room not found";
            return;
        }

        // The new room's id, so the CMS can link to it; "offline" first for an offline user.
        boolean online = environment.getUserManager().getUser(info.getId()) != null;
        this.message = (online ? "" : "offline:") + result.roomId();
    }

    /** Why the payload is refused, or null when the room may be given. */
    static String check(GiveRoomJSON json) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }

        return json.room_id > 0 ? null : "invalid room";
    }

    /**
     * Commits the copy only when it completed. Whatever stops it is rolled back before auto-commit is restored, because
     * turning auto-commit back on commits an open transaction and would keep half a room.
     */
    static RoomCopier.Result copy(Connection connection, int sourceRoomId, int ownerId, String ownerName)
            throws SQLException {
        connection.setAutoCommit(false);
        boolean committed = false;
        try {
            RoomCopier.Result result = RoomCopier.copy(connection, sourceRoomId, ownerId, ownerName);
            if (result == null) return null;
            connection.commit();
            committed = true;
            return result;
        } finally {
            if (!committed) connection.rollback();
            connection.setAutoCommit(true);
        }
    }

    static class GiveRoomJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The template room to copy. */
        @Positive(message = "invalid room")
        public int room_id = -1;
    }
}
