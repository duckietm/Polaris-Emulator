package polaris.messages.incoming.modtool;

import java.util.ArrayList;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.guides.GuardianTicket;
import polaris.hotel.modtool.ModToolChatLog;
import polaris.hotel.modtool.ModToolIssue;
import polaris.hotel.modtool.ModToolManager;
import polaris.hotel.modtool.ModToolTicketType;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.modtool.BullyReportedMessageComposer;
import polaris.messages.outgoing.modtool.HelperRequestDisabledComposer;
import polaris.messages.outgoing.modtool.ModToolReportReceivedAlertComposer;
import polaris.threading.runnables.InsertModToolIssue;

public class ReportBullyEvent extends MessageHandler {
    /** What the moderators read in a ticket the packet itself brings no text for. */
    private static final String TICKET_TEXT = "Bullying (the user is no longer in the reporter's room)";

    @Override
    public int getRatelimit() {
        return ModToolReportGate.RATE_LIMIT_MS;
    }

    @Override
    public void handle() throws Exception {
        if (!this.client.getUser().getUserStats().allowTalk()) {
            this.client.sendResponse(new HelperRequestDisabledComposer());
            return;
        }

        int userId = this.packet.readInt();
        int roomId = this.packet.readInt();

        if (!ModToolReportInputGuard.isPositiveId(userId)
                || !ModToolReportInputGuard.isPositiveId(roomId)
                || userId == this.client.getUser().getUserInfo().getId()) {
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        // The reporter's own room: a report naming another room would hand the guardians that room's chat.
        Room room = this.client.getUser().getUserInfo().getCurrentRoom();
        User user = room != null && room.getId() == roomId ? room.getUser(userId) : null;

        if (user == null) {
            this.reportToModerators(environment, userId, roomId);
            return;
        }

        if (environment.getGuideManager().getOpenReportedUserTicket(user) != null) {
            this.client.sendResponse(new BullyReportedMessageComposer(BullyReportedMessageComposer.ALREADY_REPORTED));
            return;
        }

        ArrayList<ModToolChatLog> chatLog = environment.getModToolManager().getRoomChatlog(roomId);

        if (chatLog.isEmpty()) {
            this.client.sendResponse(new BullyReportedMessageComposer(BullyReportedMessageComposer.NO_CHAT));
            return;
        }

        environment.getGuideManager().addGuardianTicket(new GuardianTicket(this.client.getUser(), user, chatLog));

        this.client.sendResponse(new BullyReportedMessageComposer(BullyReportedMessageComposer.RECEIVED));
    }

    /**
     * One of the two left the room, so the guardians have no chat to judge: the report becomes an ordinary ticket. It
     * was dropped without a word before.
     */
    private void reportToModerators(GameEnvironment environment, int userId, int roomId) {
        ModToolManager modTools = environment.getModToolManager();
        if (ModToolReportGate.refuse(this.client, modTools)) return;

        User online = environment.getUserManager().getUser(userId);
        UserInfo reported = online != null ? online.getUserInfo() : UserManager.getOfflineUserInfo(userId);

        if (reported == null) return;

        ModToolIssue issue = new ModToolIssue(
                this.client.getUser().getUserInfo().getId(),
                this.client.getUser().getUserInfo().getUsername(),
                reported.getId(),
                reported.getUsername(),
                roomId,
                TICKET_TEXT,
                ModToolTicketType.NORMAL);
        new InsertModToolIssue(issue).run();
        modTools.addTicket(issue);
        modTools.updateTicketToMods(issue);
        this.client.sendResponse(
                new ModToolReportReceivedAlertComposer(ModToolReportReceivedAlertComposer.REPORT_RECEIVED, ""));
    }
}
