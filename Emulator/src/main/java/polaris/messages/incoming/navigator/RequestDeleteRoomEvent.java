package polaris.messages.incoming.navigator;

import java.sql.Connection;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.core.TextsManager;
import polaris.hotel.GameEnvironment;
import polaris.hotel.modtool.ScripterManager;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomDeleter;
import polaris.hotel.users.User;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.generic.alerts.GenericAlertComposer;
import polaris.plugin.events.navigator.NavigatorRoomDeletedEvent;

public class RequestDeleteRoomEvent extends MessageHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(RequestDeleteRoomEvent.class);

    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        int roomId = this.packet.readInt();

        GameEnvironment environment = Emulator.getGameEnvironment();
        TextsManager texts = Emulator.getTexts();
        // A room nobody is in may be known only by its details (the owner's rooms are listed at login without
        // their contents) or not be in memory at all: deleting it from there gave no furni, bots or pets back.
        Room room = environment.getRoomManager().loadRoom(roomId, false);

        if (room != null) {
            if (room.isOwner(this.client.getUser())) {
                String refusal = refusal(room, this.client.getUser(), texts);

                if (refusal != null) {
                    this.client.sendResponse(new GenericAlertComposer(refusal));
                    return;
                }

                // RoomDeleter gives back what the room holds, so its contents must be loaded first.
                room = environment.getRoomManager().loadRoom(roomId, true);

                if (Emulator.getPluginManager()
                        .fireEvent(new NavigatorRoomDeletedEvent(this.client.getUser(), room))
                        .isCancelled()) {
                    return;
                }

                // RoomDeleter also clears the home room of everybody who had this room as theirs (a starter room
                // is the owner's), so the next login does not send them to a room that is gone.
                try (Connection connection =
                        Emulator.getDatabase().getDataSource().getConnection()) {
                    RoomDeleter.delete(room, environment, connection, Emulator.getThreading()::run);
                } catch (SQLException e) {
                    LOGGER.error("Caught SQL exception", e);
                }
            } else {
                String message = texts.getValue("scripter.warning.room.delete")
                        .replace(
                                "%username%",
                                this.client.getUser().getUserInfo().getUsername())
                        .replace("%roomname%", room.getName())
                        .replace("%roomowner%", room.getOwnerName());
                ScripterManager.scripterDetected(this.client, message);
                LOGGER.info(message);
            }
        }
    }

    /**
     * Why the room cannot be deleted, or null: a safety-locked account deletes none, a group's room holds the group (the group is deleted first), and the
     * player's own home room is where they arrive.
     */
    static String refusal(Room room, User user, TextsManager texts) {
        if (user.getUserStats() != null && user.getUserStats().safetyLocked) {
            return texts.getValue(
                    "generic.room.delete.safety_lock",
                    "Your account has a safety lock. Unlock it before you delete a room.");
        }

        boolean group = room.hasGuild();
        boolean home = room.getOwnerId() == user.getUserInfo().getId()
                && user.getUserInfo().getHomeRoom() == room.getId();

        if (!group && !home) return null;

        return texts.getValue(
                group ? "generic.room.delete.group" : "generic.room.delete.home",
                group
                        ? "This room is the home room of a group and cannot be deleted. Delete the group first."
                        : "This is your home room and cannot be deleted. Choose another home room first.");
    }
}
