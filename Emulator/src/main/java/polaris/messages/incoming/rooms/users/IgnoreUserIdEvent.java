package polaris.messages.incoming.rooms.users;

import polaris.hotel.users.User;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.rooms.users.RoomUserIgnoredComposer;

/**
 * Ignores a user by id instead of by name. The client sends it right after every call for help
 * (except the topics that keep reporter and reported in touch), so the reported user stops being
 * heard even when they already left the room; the by-name handler next door covers the in-room menu.
 */
public class IgnoreUserIdEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        int userId = this.packet.readInt();

        User self = this.client.getUser();

        if (userId <= 0 || self == null || userId == self.getUserInfo().getId()) return;

        int result = RoomUserIgnoredComposer.addedResult(self, userId);
        if (!self.getUserStats().ignoreUser(this.client, userId)) return;

        // The ignore is stored by id, so the client hears of it whether or not that user is still in the room
        // (ignored from the chat history after they left); it used to keep offering "Ignore" until a reload.
        this.client.sendResponse(new RoomUserIgnoredComposer(userId, result));
    }
}
