package polaris.messages.incoming.modtool;

import java.util.ArrayList;
import java.util.Map;
import polaris.Emulator;
import polaris.hotel.modtool.ModToolManager;
import polaris.hotel.modtool.ModToolSanctionItem;
import polaris.hotel.modtool.ModToolSanctionLevelItem;
import polaris.hotel.modtool.ModToolSanctions;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.modtool.ModToolIssueHandledComposer;
import polaris.messages.outgoing.modtool.ModeratorActionResultComposer;

public class ModToolSanctionMuteEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 2000;
    }

    @Override
    public void handle() throws Exception {
        int userId = this.packet.readInt();
        String message = ModToolInputGuard.normalize(this.packet.readString());
        int cfhTopic = this.packet.readInt();

        if (!ModToolTicketGuard.isPositiveId(userId)
                || !ModToolTicketGuard.isPositiveId(cfhTopic)
                || !ModToolInputGuard.isSafeMessage(message)) {
            return;
        }

        if (this.client.getUser().hasPermission(Permission.ACC_SUPPORTTOOL)) {
            User user = Emulator.getGameEnvironment().getUserManager().getUser(userId);

            if (user != null) {
                if (!ModToolManager.canModerateTarget(this.client.getUser(), userId)) {
                    return;
                }

                ModToolSanctions modToolSanctions =
                        Emulator.getGameEnvironment().getModToolSanctions();
                // Without sanctions the user is muted for one hour below.
                String cautionType = "MUTE";
                int cautionHours = 1;

                if (Emulator.getConfig().getBoolean("hotel.sanctions.enabled")) {
                    Map<Integer, ArrayList<ModToolSanctionItem>> modToolSanctionItemsHashMap =
                            Emulator.getGameEnvironment()
                                    .getModToolSanctions()
                                    .getSanctions(user.getUserInfo().getId());
                    ArrayList<ModToolSanctionItem> modToolSanctionItems =
                            modToolSanctionItemsHashMap.get(user.getUserInfo().getId());

                    boolean hasHistory = modToolSanctionItems != null && !modToolSanctionItemsHashMap.isEmpty();
                    int lastLevel = hasHistory ? modToolSanctionItems.getLast().sanctionLevel : 0;

                    // The mute lasts as long as the level that is applied now says. It used to take the length of
                    // the user's previous level: a mute after a 720-hour ban lasted 30 days, one after an alert
                    // (0 hours) or without any history one hour, and the mute level's own length was never used.
                    ModToolSanctionLevelItem applied = modToolSanctions.levelAfter(lastLevel);
                    int muteHours = ModToolSanctions.muteHours(applied);
                    cautionType = applied == null ? "MUTE" : applied.sanctionType;
                    cautionHours = ModToolSanctions.appliedHours(applied, muteHours);

                    // The mute ends this many hours from now, as a unix timestamp in seconds.
                    int muteDurationTimestamp = muteHours <= 0
                            ? 0
                            : ModToolManager.banExpiry(
                                    Emulator.getIntUnixTimestamp(), ModToolManager.hoursToSeconds(muteHours));

                    modToolSanctions.run(
                            userId,
                            this.client.getUser(),
                            lastLevel,
                            cfhTopic,
                            message,
                            0,
                            hasHistory,
                            muteDurationTimestamp);
                } else {
                    user.mute(60 * 60, false);
                    user.alert(message);
                    this.client
                            .getUser()
                            .whisper(Emulator.getTexts()
                                    .getValue("commands.succes.cmd_mute.muted")
                                    .replace("%user%", user.getUserInfo().getUsername()));
                }

                ModToolManager.bumpUserSettingCounter(userId, "cfh_warnings");
                ModToolManager.recordCaution(
                        userId, this.client.getUser().getUserInfo().getId(), cautionType, message, cautionHours);
                this.client.sendResponse(new ModeratorActionResultComposer(userId, true));
            } else {
                this.client.sendResponse(new ModeratorActionResultComposer(userId, false));
                this.client.sendResponse(new ModToolIssueHandledComposer(Emulator.getTexts()
                        .getValue("generic.user.not_found")
                        .replace("%user%", Emulator.getConfig().getValue("hotel.player.name"))));
            }
        }
    }
}
