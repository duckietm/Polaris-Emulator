package polaris.hotel.commands;

import java.time.Instant;
import polaris.Emulator;
import polaris.hotel.campaign.calendar.CalendarCampaign;
import polaris.hotel.campaign.calendar.CalendarSchedule;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.rooms.RoomChatMessageBubbles;
import polaris.messages.outgoing.events.calendar.AdventCalendarDataComposer;
import polaris.messages.outgoing.hotelway.nux.NuxAlertComposer;

public class CalendarCommand extends Command {
    public CalendarCommand() {
        super(
                "cmd_calendar",
                Emulator.getTexts().getValue("commands.keys.cmd_calendar").split(";"));
    }

    @Override
    public boolean handle(GameClient gameClient, String[] params) throws Exception {
        if (Emulator.getConfig().getBoolean("hotel.calendar.enabled")) {
            String campaignName = Emulator.getConfig().getValue("hotel.calendar.default");

            if (params.length > 1 && gameClient.getUser().hasPermission("cmd_calendar_staff")) {
                campaignName = params[1];
            }
            CalendarCampaign campaign =
                    Emulator.getGameEnvironment().getCalendarManager().getCalendarCampaign(campaignName);
            if (campaign == null) {
                gameClient
                        .getUser()
                        .whisperLocalizedOrDefault(
                                "commands.error.cmd_calendar.not_found",
                                "That calendar campaign does not exist.",
                                RoomChatMessageBubbles.ALERT);
                return true;
            }
            AdventCalendarDataComposer calendar = CalendarSchedule.dataFor(
                    campaign, gameClient.getUser(), Instant.now().getEpochSecond());
            if (calendar == null) {
                gameClient
                        .getUser()
                        .whisperLocalizedOrDefault(
                                "commands.error.cmd_calendar.not_running",
                                "That calendar campaign is not running at the moment.",
                                RoomChatMessageBubbles.ALERT);
                return true;
            }
            gameClient.sendResponse(calendar);
            gameClient.sendResponse(new NuxAlertComposer("openView/calendar"));
        }

        return true;
    }
}
