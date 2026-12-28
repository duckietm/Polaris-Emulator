package polaris.messages.incoming.modtool;

import polaris.Emulator;
import polaris.hotel.modtool.ModToolManager;
import polaris.hotel.modtool.ModToolPermissions;
import polaris.hotel.modtool.ModToolPickedSanction;
import polaris.hotel.modtool.ScripterManager;
import polaris.hotel.permissions.Permission;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.modtool.ModeratorActionResultComposer;

public class ModToolSanctionBanEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 2000;
    }

    public static final int BAN_18_HOURS = 3;
    public static final int BAN_7_DAYS = 4;
    public static final int BAN_30_DAYS_STEP_1 = 5;
    public static final int BAN_30_DAYS_STEP_2 = 7;
    public static final int BAN_100_YEARS = 6;
    public static final int BAN_AVATAR_ONLY_100_YEARS = 106;

    public final int DAY_IN_SECONDS = 24 * 60 * 60;

    @Override
    public void handle() throws Exception {
        int userId = this.packet.readInt();
        String message = ModToolInputGuard.normalize(this.packet.readString());
        int cfhTopic = this.packet.readInt();
        int banType = this.packet.readInt();
        this.packet.readBoolean();
        int issueId = 0;

        if (this.packet.bytesAvailable() > 0) {
            issueId = this.packet.readInt();
        }

        int duration = 0;

        if (!ModToolTicketGuard.isPositiveId(userId)
                || !ModToolTicketGuard.isPositiveId(cfhTopic)
                || !ModToolInputGuard.isSafeMessage(message)) {
            return;
        }

        switch (banType) {
            case BAN_18_HOURS:
                duration = 18 * 60 * 60;
                break;
            case BAN_7_DAYS:
                duration = 7 * this.DAY_IN_SECONDS;
                break;
            case BAN_30_DAYS_STEP_1:
            case BAN_30_DAYS_STEP_2:
                duration = 30 * this.DAY_IN_SECONDS;
                break;
            case BAN_100_YEARS:
            case BAN_AVATAR_ONLY_100_YEARS:
                duration = Emulator.getIntUnixTimestamp();
                break;
            default:
                // An unknown ban type used to fall through as a ban of length zero.
                return;
        }
        if (this.client.getUser().hasPermission(Permission.ACC_SUPPORTTOOL)) {
            if (ModToolPermissions.refusesAction(this.client, Permission.ACC_MODTOOL_USER_BAN, userId)) return;

            // As the mute, trade lock and alert do: a moderator never bans a colleague of the same or higher rank.
            boolean banned = ModToolManager.canModerateTarget(this.client.getUser(), userId)
                    && (banType == BAN_100_YEARS
                            ? ModToolPickedSanction.banWithComputer(
                                    this.client.getUser(), userId, message, duration, cfhTopic)
                            : ModToolPickedSanction.ban(this.client.getUser(), userId, message, duration, cfhTopic));

            if (banned) {
                ModToolTicketSanctionLog.log(this.client.getUser(), issueId, "BAN", userId, cfhTopic);
            }

            this.client.sendResponse(new ModeratorActionResultComposer(userId, banned));
        } else {
            ScripterManager.scripterDetected(
                    this.client,
                    Emulator.getTexts()
                            .getValue("scripter.warning.modtools.ban")
                            .replace(
                                    "%username%",
                                    this.client.getUser().getUserInfo().getUsername()));
        }
    }
}
