package polaris.messages.outgoing.modtool;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import polaris.Emulator;
import polaris.hotel.modtool.ModToolCategory;
import polaris.hotel.modtool.ModToolIssue;
import polaris.hotel.modtool.ModToolPermissions;
import polaris.hotel.modtool.ModToolTicketState;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

public class ModToolComposer extends MessageComposer {
    private final User user;

    public ModToolComposer(User user) {
        this.user = user;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.ModToolComposer);

        if (this.user.hasPermission(Permission.ACC_MODTOOL_TICKET_Q)) {
            List<ModToolIssue> openTickets =
                    oldestOpen(Emulator.getGameEnvironment().getModToolManager().getTickets());

            this.response.appendInt(openTickets.size());

            for (ModToolIssue ticket : openTickets) {
                ticket.serialize(this.response);
            }
        } else {
            this.response.appendInt(0);
        }

        synchronized (Emulator.getGameEnvironment().getModToolManager().getPresets()) {
            this.response.appendInt(Emulator.getGameEnvironment()
                    .getModToolManager()
                    .getPresets()
                    .get("user")
                    .size());
            for (String s : Emulator.getGameEnvironment()
                    .getModToolManager()
                    .getPresets()
                    .get("user")) {
                this.response.appendString(s);
            }
        }

        this.response.appendInt(
                Emulator.getGameEnvironment().getModToolManager().getCategory().size());

        for (ModToolCategory category :
                Emulator.getGameEnvironment().getModToolManager().getCategory().values()) {
            this.serializeCategory(category);
        }

        this.response.appendBoolean(
                this.user.hasPermission(Permission.ACC_MODTOOL_TICKET_Q)); // ticketQueueueuhuehuehuehue
        boolean perAction = ModToolPermissions.perAction();
        boolean userLogs = this.user.hasPermission(Permission.ACC_MODTOOL_USER_LOGS);
        boolean roomInfo = this.user.hasPermission(Permission.ACC_MODTOOL_ROOM_INFO);
        boolean roomLogs = this.user.hasPermission(Permission.ACC_MODTOOL_ROOM_LOGS);
        boolean mayAlert = this.user.hasPermission(Permission.ACC_MODTOOL_USER_ALERT);
        boolean mayKick = this.user.hasPermission(Permission.ACC_MODTOOL_USER_KICK);

        this.response.appendBoolean(userLogs || (perAction && roomLogs));
        this.response.appendBoolean(mayAlert);
        this.response.appendBoolean(mayKick);
        this.response.appendBoolean(this.user.hasPermission(Permission.ACC_MODTOOL_USER_BAN));
        this.response.appendBoolean(perAction ? mayAlert : roomInfo);
        this.response.appendBoolean(perAction ? mayKick : roomLogs);

        synchronized (Emulator.getGameEnvironment().getModToolManager().getPresets()) {
            this.response.appendInt(Emulator.getGameEnvironment()
                    .getModToolManager()
                    .getPresets()
                    .get("room")
                    .size());
            for (String s : Emulator.getGameEnvironment()
                    .getModToolManager()
                    .getPresets()
                    .get("room")) {
                this.response.appendString(s);
            }
        }

        return this.response;
    }

    /** The most reports the list opens with; the ones waiting longest go first. */
    static final int MAX_TICKETS = 200;

    static List<ModToolIssue> oldestOpen(Map<Integer, ModToolIssue> tickets) {
        List<ModToolIssue> open = new ArrayList<>();

        synchronized (tickets) {
            for (ModToolIssue ticket : tickets.values()) {
                if (ticket.state != ModToolTicketState.CLOSED) open.add(ticket);
            }
        }

        open.sort(Comparator.<ModToolIssue>comparingInt(ticket -> ticket.timestamp)
                .thenComparingInt(ticket -> ticket.id));

        return open.size() > MAX_TICKETS ? open.subList(0, MAX_TICKETS) : open;
    }

    private void serializeCategory(ModToolCategory category) {
        this.response.appendString(category.getName());

        //

        //

    }

    public User getUser() {
        return user;
    }
}
