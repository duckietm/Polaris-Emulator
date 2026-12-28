package polaris.messages.incoming.modtool;

import polaris.Emulator;
import polaris.hotel.modtool.ModToolManager;
import polaris.hotel.modtool.ModToolPermissions;
import polaris.hotel.modtool.ScripterManager;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.Room;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.modtool.ModToolIssueHandledComposer;

public class ModToolRoomAlertEvent extends MessageHandler {
    /** {@code ModeratorActionMessageComposer}: 0 caution, 1 caution and kick, 3 message, 4 message and kick. */
    private static final int CAUTION = 0;

    private static final int CAUTION_AND_KICK = 1;

    @Override
    public void handle() throws Exception {
        if (this.client.getUser().hasPermission(Permission.ACC_SUPPORTTOOL)) {
            int action = this.packet.readInt();
            String message = ModToolInputGuard.normalize(this.packet.readString());

            if (!ModToolInputGuard.isSafeMessage(message)) {
                return;
            }

            if (ModToolPermissions.refuses(this.client, Permission.ACC_MODTOOL_USER_ALERT)) return;

            Room room = this.client.getUser().getUserInfo().getCurrentRoom();
            if (room != null) {
                room.sendComposer(alertOf(action, message).compose());
            }
        } else {
            ScripterManager.scripterDetected(
                    this.client,
                    Emulator.getTexts()
                            .getValue("scripter.warning.roomalert")
                            .replace(
                                    "%username%",
                                    this.client.getUser().getUserInfo().getUsername()));
        }
    }

    /** A caution to the room looks like a caution to one user; a message does not. */
    private static MessageComposer alertOf(int action, String message) {
        return action == CAUTION || action == CAUTION_AND_KICK
                ? ModToolManager.caution(message)
                : new ModToolIssueHandledComposer(message);
    }
}
