package polaris.messages.incoming.modtool;

import java.util.ArrayList;
import java.util.Map;
import polaris.Emulator;
import polaris.hotel.modtool.ModToolBanType;
import polaris.hotel.modtool.ModToolManager;
import polaris.hotel.modtool.ModToolSanctionItem;
import polaris.hotel.modtool.ModToolSanctions;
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
            // As the mute, trade lock and alert do: a moderator never bans a colleague of the same or higher rank.
            if (!ModToolManager.canModerateTarget(this.client.getUser(), userId)) {
                return;
            }

            ModToolSanctions modToolSanctions = Emulator.getGameEnvironment().getModToolSanctions();

            if (Emulator.getConfig().getBoolean("hotel.sanctions.enabled")) {
                Map<Integer, ArrayList<ModToolSanctionItem>> modToolSanctionItemsHashMap =
                        Emulator.getGameEnvironment().getModToolSanctions().getSanctions(userId);
                ArrayList<ModToolSanctionItem> modToolSanctionItems = modToolSanctionItemsHashMap.get(userId);

                if (modToolSanctionItems != null && !modToolSanctionItemsHashMap.isEmpty()) {
                    ModToolSanctionItem item = modToolSanctionItems.getLast();

                    if (item.probationTimestamp > 0 && item.probationTimestamp >= Emulator.getIntUnixTimestamp()) {
                        modToolSanctions.run(
                                userId, this.client.getUser(), item.sanctionLevel, cfhTopic, message, 0, false, 0);
                    } else {
                        modToolSanctions.run(
                                userId, this.client.getUser(), item.sanctionLevel, cfhTopic, message, 0, false, 0);
                    }
                } else {
                    modToolSanctions.run(userId, this.client.getUser(), 0, cfhTopic, message, 0, false, 0);
                }
            } else {
                Emulator.getGameEnvironment()
                        .getModToolManager()
                        .ban(userId, this.client.getUser(), message, duration, ModToolBanType.ACCOUNT, cfhTopic);
            }

            ModToolManager.bumpUserSettingCounter(userId, "cfh_bans");
            this.client.sendResponse(new ModeratorActionResultComposer(userId, true));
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
