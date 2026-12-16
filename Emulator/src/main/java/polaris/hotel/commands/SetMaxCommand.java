package polaris.hotel.commands;

import polaris.Emulator;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomChatMessageBubbles;

public class SetMaxCommand extends Command {
    public SetMaxCommand() {
        super(
                "cmd_setmax",
                Emulator.getTexts().getValue("commands.keys.cmd_setmax").split(";"));
    }

    @Override
    public boolean handle(GameClient gameClient, String[] params) throws Exception {
        if (params.length >= 2) {
            int max;
            try {
                max = Integer.parseInt(params[1]);
            } catch (Exception _) {
                // Not a number: same answer as an out of range one instead of saying the line.
                max = -1;
            }

            if (gameClient.getUser().getUserInfo().getCurrentRoom() == null) {
                return true;
            }

            // A value-2 permission passes for anyone with rights here: the room's limit is its owner's call.
            if (!gameClient.getUser().getUserInfo().getCurrentRoom().isOwner(gameClient.getUser())) {
                gameClient.getUser().whisperLocalized("generic.cannot_do_that", RoomChatMessageBubbles.ALERT);
                return true;
            }

            if (max > 0 && max < 9999) {
                Room room = gameClient.getUser().getUserInfo().getCurrentRoom();
                boolean raised = max > room.getUsersMax();
                room.setUsersMax(max);
                // Saved with the room (it was lost on the next load), and a higher limit lets the waiters in, as
                // the room settings do.
                room.setNeedsUpdate(true);
                if (raised) room.gameEnvironment().getRoomManager().admitNextQueuedUser(room);
                gameClient
                        .getUser()
                        .whisper(
                                Emulator.getTexts()
                                        .getValue("commands.success.cmd_setmax")
                                        .replace("%value%", max + ""),
                                RoomChatMessageBubbles.ALERT);
                return true;
            } else {
                gameClient
                        .getUser()
                        .whisper(
                                Emulator.getTexts().getValue("commands.error.cmd_setmax.invalid_number"),
                                RoomChatMessageBubbles.ALERT);
                return true;
            }
        } else {
            gameClient
                    .getUser()
                    .whisper(
                            Emulator.getTexts().getValue("commands.error.cmd_setmax.forgot_number"),
                            RoomChatMessageBubbles.ALERT);
            return true;
        }
    }
}
