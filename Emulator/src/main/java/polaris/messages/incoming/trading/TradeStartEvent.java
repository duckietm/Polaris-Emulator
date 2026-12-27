package polaris.messages.incoming.trading;

import polaris.Emulator;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomChatMessageBubbles;
import polaris.hotel.rooms.RoomRightLevels;
import polaris.hotel.rooms.RoomTrade;
import polaris.hotel.rooms.RoomUnitStatus;
import polaris.hotel.users.User;
import polaris.hotel.users.UserBlockRules;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.trading.TradeStartFailComposer;

public class TradeStartEvent extends MessageHandler {
    private static final int TRADE_COOLDOWN_SECONDS = 10;

    @Override
    public void handle() throws Exception {
        int userId = this.packet.readInt();

        Room room = this.client.getUser().getUserInfo().getCurrentRoom();
        if (room != null) {
            if (userId >= 0 && userId != this.client.getUser().getRoomUnit().getId()) {
                User targetUser = room.getUserByRoomUnitId(userId);

                boolean tradeAnywhere = this.client.getUser().hasPermission(Permission.ACC_TRADE_ANYWHERE);

                if (!RoomTrade.TRADING_ENABLED && !tradeAnywhere) {
                    this.client.sendResponse(
                            new TradeStartFailComposer(TradeStartFailComposer.HOTEL_TRADING_NOT_ALLOWED));
                    return;
                }

                if (!tradeAnywhere
                        && !roomAllowsTrade(
                                room.getTradeMode(),
                                this.client.getUser().getRoomUnit().getRightsLevel(),
                                targetUser == null
                                        ? null
                                        : targetUser.getRoomUnit().getRightsLevel())) {
                    this.client.sendResponse(
                            new TradeStartFailComposer(TradeStartFailComposer.ROOM_TRADING_NOT_ALLOWED));
                    return;
                }

                if (targetUser == null) return;

                int starterId = this.client.getUser().getUserInfo().getId();
                if (targetUser.getUserStats().userIgnored(starterId)
                        || UserBlockRules.refusesContact(targetUser, starterId)) {
                    this.client.sendResponse(new TradeStartFailComposer(
                            TradeStartFailComposer.TARGET_TRADING_NOT_ALLOWED,
                            targetUser.getUserInfo().getUsername()));
                    return;
                }

                if (this.client.getUser().getRoomUnit().hasStatus(RoomUnitStatus.TRADING)) {
                    this.client.sendResponse(new TradeStartFailComposer(TradeStartFailComposer.YOU_ALREADY_TRADING));
                    return;
                }

                if (!this.client.getUser().getUserStats().allowTrade()) {
                    this.client.sendResponse(new TradeStartFailComposer(TradeStartFailComposer.YOU_TRADING_OFF));
                    return;
                }

                if (targetUser.getRoomUnit().hasStatus(RoomUnitStatus.TRADING)) {
                    this.client.sendResponse(new TradeStartFailComposer(
                            TradeStartFailComposer.TARGET_ALREADY_TRADING,
                            targetUser.getUserInfo().getUsername()));
                    return;
                }

                if (!targetUser.getUserStats().allowTrade()) {
                    this.client.sendResponse(new TradeStartFailComposer(
                            TradeStartFailComposer.TARGET_TRADING_NOT_ALLOWED,
                            targetUser.getUserInfo().getUsername()));
                    return;
                }

                int now = Emulator.getIntUnixTimestamp();
                if (now - this.client.getUser().getUserStats().lastTradeTimestamp <= TRADE_COOLDOWN_SECONDS) {
                    this.client
                            .getUser()
                            .whisperLocalizedOrDefault(
                                    "trade.start.cooldown",
                                    "Please wait a few seconds before you start another trade.",
                                    RoomChatMessageBubbles.ALERT);
                    return;
                }

                this.client.getUser().getUserStats().lastTradeTimestamp = now;
                room.startTrade(this.client.getUser(), targetUser);
            }
        }
    }

    /**
     * Whether the room's trade setting lets these two trade, by the client's own rule (AvatarInfoUtilities): 0 nobody,
     * 1 when either of them controls the room (any rights level but none or group member), 2 everyone.
     */
    static boolean roomAllowsTrade(int tradeMode, RoomRightLevels starter, RoomRightLevels target) {
        return switch (tradeMode) {
            case 1 -> controlsRoom(starter) || controlsRoom(target);
            case 2 -> true;
            default -> false;
        };
    }

    private static boolean controlsRoom(RoomRightLevels level) {
        return level != null && level != RoomRightLevels.NONE && level != RoomRightLevels.GUILD_RIGHTS;
    }
}
