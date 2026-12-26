package polaris.messages.incoming.modtool;

import java.util.ArrayList;
import java.util.List;
import polaris.Emulator;
import polaris.hotel.guides.GuardianTicket;
import polaris.hotel.modtool.CfhActionType;
import polaris.hotel.modtool.CfhTopic;
import polaris.hotel.modtool.ModToolChatLog;
import polaris.hotel.modtool.ModToolIssue;
import polaris.hotel.modtool.ModToolTicketState;
import polaris.hotel.modtool.ModToolTicketType;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.modtool.BullyReportedMessageComposer;
import polaris.messages.outgoing.modtool.HelperRequestDisabledComposer;
import polaris.messages.outgoing.modtool.ModToolIssueHandledComposer;
import polaris.messages.outgoing.modtool.ModToolReportReceivedAlertComposer;
import polaris.messages.outgoing.modtool.ReportRoomFormComposer;
import polaris.messages.outgoing.rooms.users.RoomUserIgnoredComposer;
import polaris.threading.runnables.InsertModToolIssue;

public class ReportEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (!this.client.getUser().getUserStats().allowTalk()) {
            this.client.sendResponse(new HelperRequestDisabledComposer());
            return;
        }

        String message = ModToolReportInputGuard.normalize(this.packet.readString());
        int topic = this.packet.readInt();
        int userId = this.packet.readInt();
        int roomId = this.packet.readInt();
        // The picked chat lines (user id, text) come before the reporter fields. Unread, the reporter name was read
        // from the first line's bytes and every room or bully report with picked chat got garbage contact text.
        // They only point at lines of the hotel's own chat log, which is the evidence: see ModToolEvidence.
        int chatEntries = this.packet.readInt();
        ArrayList<ModToolChatLog> pickedLines = new ArrayList<>();
        for (int i = 0; i < chatEntries && this.packet.bytesAvailable() > 0; i++) {
            int speakerId = this.packet.readInt();
            String line = "";
            if (this.packet.bytesAvailable() > 0) line = this.packet.readString();
            if (i < ModToolReportInputGuard.MAX_PRIVATE_CHAT_LOGS) {
                pickedLines.add(new ModToolChatLog(0, speakerId, "", ModToolReportInputGuard.normalize(line)));
            }
        }
        // Official class_2390 and friends end with the unlawful-activity reporter name and
        // e-mail; older clients stop before them, so they are read only while bytes remain.
        String reporterName = "";
        String reporterEmail = "";

        if (this.packet.bytesAvailable() > 0) {
            reporterName = this.packet.readString();
        }

        if (this.packet.bytesAvailable() > 0) {
            reporterEmail = this.packet.readString();
        }

        if (!ModToolReportInputGuard.isValidReportMessage(message)
                || topic <= 0
                || (userId != -1 && !ModToolReportInputGuard.isPositiveId(userId))
                || !ModToolReportInputGuard.isPositiveId(roomId)
                || userId == this.client.getUser().getUserInfo().getId()) {
            return;
        }

        message = ModToolReportInputGuard.withReporterContact(message, reporterName, reporterEmail);

        CfhTopic cfhTopic = Emulator.getGameEnvironment().getModToolManager().getCfhTopic(topic);

        if (cfhTopic == null) {
            return;
        }

        Room room = Emulator.getGameEnvironment().getRoomManager().getRoom(roomId);
        List<ModToolIssue> issues =
                Emulator.getGameEnvironment().getModToolManager().openTicketsForUser(this.client.getUser());
        if (!issues.isEmpty()) {
            // this.client.sendResponse(new GenericAlertComposer("You've got still a pending ticket. Wait till the
            // moderators are done reviewing your ticket."));
            this.client.sendResponse(new ReportRoomFormComposer(issues));
            return;
        }

        if (userId != -1) {
            this.reportUser(cfhTopic, topic, userId, roomId, message, pickedLines);
        } else {
            this.reportRoom(cfhTopic, topic, room, roomId, message, pickedLines);
        }
    }

    /** A report of a user: to the guardians when the topic asks for them and some are on duty, else a ticket. */
    private void reportUser(
            CfhTopic cfhTopic,
            int topic,
            int userId,
            int roomId,
            String message,
            ArrayList<ModToolChatLog> pickedLines) {
        User reported = Emulator.getGameEnvironment().getUserManager().getUser(userId);

        // The guardians judge a user who is in the hotel; anyone else is a ticket for the moderators. A report of a
        // user who had logged out used to be dropped without a ticket or an answer.
        UserInfo reportedInfo = reported != null ? reported.getUserInfo() : UserManager.getOfflineUserInfo(userId);

        if (reportedInfo == null) return;

        if (reported != null
                && cfhTopic.action == CfhActionType.GUARDIANS
                && ModToolReportInputGuard.isGuardianReportRoom(
                        roomId, currentRoomId(this.client.getUser()), currentRoomId(reported))
                && Emulator.getGameEnvironment().getGuideManager().activeGuardians()) {
            this.reportToGuardians(reported, roomId);
            return;
        }

        ModToolIssue issue = new ModToolIssue(
                this.client.getUser().getUserInfo().getId(),
                this.client.getUser().getUserInfo().getUsername(),
                reportedInfo.getId(),
                reportedInfo.getUsername(),
                roomId,
                message,
                ModToolTicketType.NORMAL);
        issue.category = topic;
        issue.chatLogs = pickedLines;
        new InsertModToolIssue(issue).run();

        Emulator.getGameEnvironment().getModToolManager().addTicket(issue);
        Emulator.getGameEnvironment().getModToolManager().updateTicketToMods(issue);
        this.client.sendResponse(new ModToolReportReceivedAlertComposer(
                ModToolReportReceivedAlertComposer.REPORT_RECEIVED, cfhTopic.reply));

        this.scheduleAutomaticAnswer(cfhTopic, issue);
    }

    private static int currentRoomId(User user) {
        Room room = user.getUserInfo().getCurrentRoom();
        return room != null ? room.getId() : 0;
    }

    /** Opens a guardian case with the room's chat, unless one is open for the user or there is no chat. */
    private void reportToGuardians(User reported, int roomId) {
        GuardianTicket ticket = Emulator.getGameEnvironment().getGuideManager().getOpenReportedUserTicket(reported);

        if (ticket != null) {
            this.client.sendResponse(new BullyReportedMessageComposer(BullyReportedMessageComposer.ALREADY_REPORTED));
            return;
        }

        ArrayList<ModToolChatLog> chatLog =
                Emulator.getGameEnvironment().getModToolManager().getRoomChatlog(roomId);

        if (chatLog.isEmpty()) {
            this.client.sendResponse(new BullyReportedMessageComposer(BullyReportedMessageComposer.NO_CHAT));
            return;
        }

        Emulator.getGameEnvironment()
                .getGuideManager()
                .addGuardianTicket(new GuardianTicket(this.client.getUser(), reported, chatLog));

        this.client.sendResponse(new BullyReportedMessageComposer(BullyReportedMessageComposer.RECEIVED));
    }

    /** A report of a room opens a ticket against its owner. */
    private void reportRoom(
            CfhTopic cfhTopic,
            int topic,
            Room room,
            int roomId,
            String message,
            ArrayList<ModToolChatLog> pickedLines) {
        ModToolIssue issue = new ModToolIssue(
                this.client.getUser().getUserInfo().getId(),
                this.client.getUser().getUserInfo().getUsername(),
                room != null ? room.getOwnerId() : 0,
                room != null ? room.getOwnerName() : "",
                roomId,
                message,
                ModToolTicketType.ROOM);
        issue.category = topic;
        issue.chatLogs = pickedLines;
        new InsertModToolIssue(issue).run();

        // The topic's reply, as a user report answers: this used to echo the reporter's own message back.
        this.client.sendResponse(new ModToolReportReceivedAlertComposer(
                ModToolReportReceivedAlertComposer.REPORT_RECEIVED, cfhTopic.reply));
        Emulator.getGameEnvironment().getModToolManager().addTicket(issue);
        Emulator.getGameEnvironment().getModToolManager().updateTicketToMods(issue);

        this.scheduleAutomaticAnswer(cfhTopic, issue);
    }

    /**
     * A topic the moderators do not handle themselves is answered 30 seconds later, when the ticket is still open:
     * the reported user is ignored for an auto-ignore topic, the topic's reply is shown and the ticket is closed.
     */
    private void scheduleAutomaticAnswer(CfhTopic cfhTopic, ModToolIssue issue) {
        if (cfhTopic.action == CfhActionType.MODS) return;

        Emulator.getThreading()
                .run(
                        () -> {
                            if (issue.state != ModToolTicketState.OPEN) return;

                            // A reporter who left within the 30 seconds has no one to ignore or tell; the ticket is
                            // still closed, where the missing reporter used to throw before it was.
                            if (this.client.getUser() == null) {
                                Emulator.getGameEnvironment()
                                        .getModToolManager()
                                        .closeTicketAsHandled(issue, null);
                                return;
                            }

                            if (cfhTopic.action == CfhActionType.AUTO_IGNORE
                                    && this.client.getUser().getUserStats().ignoreUser(this.client, issue.reportedId)) {
                                User reported = Emulator.getGameEnvironment()
                                        .getUserManager()
                                        .getUser(issue.reportedId);
                                if (reported != null) {
                                    this.client.sendResponse(
                                            new RoomUserIgnoredComposer(reported, RoomUserIgnoredComposer.IGNORED));
                                }
                            }

                            this.client.sendResponse(new ModToolIssueHandledComposer(cfhTopic.reply).compose());
                            Emulator.getGameEnvironment().getModToolManager().closeTicketAsHandled(issue, null);
                        },
                        30 * 1000);
    }
}
