package polaris.messages.incoming.modtool;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import polaris.Emulator;
import polaris.hotel.guilds.forums.ForumThread;
import polaris.hotel.guilds.forums.ForumThreadComment;
import polaris.hotel.modtool.ModToolChatLog;
import polaris.hotel.modtool.ModToolEvidence;
import polaris.hotel.modtool.ModToolIssue;
import polaris.hotel.modtool.ModToolIssueChatlogType;
import polaris.hotel.modtool.ModToolManager;
import polaris.hotel.modtool.ModToolPermissions;
import polaris.hotel.modtool.ModToolTicketType;
import polaris.hotel.modtool.ScripterManager;
import polaris.hotel.modtool.WordFilter;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.UserInfo;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.modtool.ModToolIssueChatlogComposer;

public class ModToolRequestIssueChatlogEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getUser().hasPermission(Permission.ACC_SUPPORTTOOL)) {
            int ticketId = this.packet.readInt();

            if (!ModToolTicketGuard.isPositiveId(ticketId)) {
                return;
            }

            if (ModToolPermissions.refuses(this.client, Permission.ACC_MODTOOL_TICKET_Q)) return;

            ModToolIssue issue =
                    Emulator.getGameEnvironment().getModToolManager().getTicket(ticketId);

            if (issue != null) {
                ModToolManager modTools = Emulator.getGameEnvironment().getModToolManager();
                List<ModToolChatLog> chatlog = new ArrayList<>();
                ModToolIssueChatlogType chatlogType = ModToolIssueChatlogType.CHAT;
                int messageIndex = -1;

                if (issue.type == ModToolTicketType.IM) {
                    chatlogType = ModToolIssueChatlogType.IM;
                    chatlog = modTools.getMessengerChatlogAround(issue.reportedId, issue.senderId, issue.timestamp);
                } else if (issue.type == ModToolTicketType.DISCUSSION) {
                    chatlogType = issue.commentId == -1
                            ? ModToolIssueChatlogType.FORUM_THREAD
                            : ModToolIssueChatlogType.FORUM_COMMENT;

                    ForumThread thread = ForumThread.getById(issue.threadId);

                    if (thread != null) {
                        Map<Integer, String> names = new HashMap<>();

                        for (ForumThreadComment comment : thread.getComments()) {
                            boolean reported = comment.getCommentId() == issue.commentId;
                            if (reported) messageIndex = comment.getIndex();

                            chatlog.add(new ModToolChatLog(
                                    comment.getCreatedAt(),
                                    comment.getUserId(),
                                    names.computeIfAbsent(comment.getUserId(), ModToolRequestIssueChatlogEvent::nameOf),
                                    comment.getMessage(),
                                    reported));
                        }
                    }
                } else if (issue.type == ModToolTicketType.PHOTO) {
                    if (issue.photoItem != null) {
                        chatlogType = ModToolIssueChatlogType.PHOTO;
                        chatlog = modTools.getRoomChatlogAround(issue.roomId, issue.timestamp);
                    }
                } else if (issue.roomId > 0) {
                    chatlog = modTools.getRoomChatlogAround(issue.roomId, issue.timestamp);
                } else {
                    chatlog.addAll(modTools.getUserChatlogAround(issue.reportedId, issue.timestamp));
                    chatlog.addAll(modTools.getUserChatlogAround(issue.senderId, issue.timestamp));
                }

                if (issue.chatLogs != null) {
                    WordFilter filter = Emulator.getGameEnvironment().getWordFilter();
                    chatlog = ModToolEvidence.highlight(chatlog, issue.chatLogs, text -> filter.filter(text, null));
                }

                Room room = ModToolRoomLookup.find(Emulator.getGameEnvironment().getRoomManager(), issue.roomId);
                String roomName = "";

                if (room != null) {
                    roomName = room.getName();
                }
                this.client.sendResponse(
                        new ModToolIssueChatlogComposer(issue, chatlog, roomName, chatlogType, messageIndex));
            }
        } else {
            ScripterManager.scripterDetected(
                    this.client,
                    Emulator.getTexts()
                            .getValue("scripter.warning.modtools.chatlog")
                            .replace(
                                    "%username%",
                                    this.client.getUser().getUserInfo().getUsername()));
        }
    }

    /** The name of a forum writer, who is mostly not online when a moderator reads the thread. */
    private static String nameOf(int userId) {
        UserInfo info = ModToolAlertEvent.users().getUserInfo(userId);

        return info == null ? "" : info.getUsername();
    }
}
