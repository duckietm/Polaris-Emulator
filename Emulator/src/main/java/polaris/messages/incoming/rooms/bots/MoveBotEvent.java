package polaris.messages.incoming.rooms.bots;

import polaris.hotel.bots.Bot;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomPlayTestSupport;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUserRotation;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.rooms.users.RoomUserStatusComposer;

/**
 * A rentable bot moved or turned like furni (the official client's infostand Move and Rotate, and shift-click): bot
 * id, tile x, tile y, direction (0 to 7). Allowed for whoever has rights in the room or owns the bot, and never in
 * play-test mode. The bot is set down on a walkable tile; one that roams walks on from there.
 */
public class MoveBotEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Room room = this.client.getUser().getUserInfo().getCurrentRoom();
        if (room == null) return;

        Bot bot = room.getBot(Math.abs(this.packet.readInt()));
        int x = this.packet.readInt();
        int y = this.packet.readInt();
        int direction = this.packet.readInt();

        if (bot == null || bot.getRoomUnit() == null) return;
        if (RoomPlayTestSupport.isRestricted(this.client.getUser())) return;

        boolean owner = bot.getOwnerId() == this.client.getUser().getUserInfo().getId();
        if (!owner && !room.hasRights(this.client.getUser())) return;

        if (direction < 0 || direction > 7) return;

        RoomTile tile = room.getLayout().getTile((short) x, (short) y);
        if (tile == null || !tile.isWalkable()) return;

        RoomUnit unit = bot.getRoomUnit();
        // Turning in place keeps the tile; a move needs a free one, as placing a bot does: the bot used to be set on
        // top of a player or another bot, and at floor height under the furni on the tile.
        boolean sameTile = unit.getCurrentLocation() == tile;
        if (!sameTile && (room.hasUsersAt(tile.x, tile.y) || room.hasBotsAt(tile.x, tile.y))) return;

        unit.stopWalking();
        unit.setLocation(tile);
        unit.setPreviousLocation(tile);
        unit.setZ(room.getTopHeightAt(tile.x, tile.y));
        unit.setPreviousLocationZ(unit.getZ());
        unit.setRotation(RoomUserRotation.fromValue(direction));
        room.sendComposer(new RoomUserStatusComposer(unit).compose());
        bot.needsUpdate(true);
    }
}
