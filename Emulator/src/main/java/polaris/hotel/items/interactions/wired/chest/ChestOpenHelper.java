package polaris.hotel.items.interactions.wired.chest;

import polaris.hotel.gameclients.GameClient;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.messages.outgoing.generic.alerts.UpdateFailedComposer;
import polaris.messages.outgoing.rooms.items.ChestCoinsComposer;
import polaris.messages.outgoing.rooms.items.ChestOpenComposer;

/**
 * The AIR open flow (WiredChestController): using the furni makes the server answer
 * {@code ChestOpen(chestId)}; the client then asks for the contents with its own open request and
 * gets {@code ChestCoins} (coin chest) or {@code ChestFurniChunk} fragments (furni chest). The
 * window's settings come from the furni data, not from a packet.
 */
public final class ChestOpenHelper {
    /** The official text of a chest that is closed to the player. */
    static final String CAN_NOT_OPEN = "wiredfurni.error.can_not_open_chest";

    private ChestOpenHelper() {}

    /**
     * Whether this player may look inside: everyone when the chest says so, else its owner and who may read the room's
     * wired (AIR {@code WiredChestWrapperView}).
     */
    public static boolean mayOpen(InteractionWiredChest chest, User user, Room room) {
        if (chest == null || user == null || room == null) return false;
        return chest.getContents().isAccessOpen()
                || user.getUserInfo().getId() == chest.getUserId()
                || room.canInspectWired(user);
    }

    /** The furni was used: invite the client to open the chest. */
    public static void open(GameClient client, InteractionWiredChest chest, Room room) {
        if (client == null || chest == null || room == null) return;
        if (refused(client, chest, room)) return;

        client.sendResponse(new ChestOpenComposer(chest.getId()));
    }

    /** Tells a player the chest is private when it is closed to them. */
    private static boolean refused(GameClient client, InteractionWiredChest chest, Room room) {
        if (mayOpen(chest, client.getUser(), room)) return false;

        client.sendResponse(new UpdateFailedComposer(CAN_NOT_OPEN));
        return true;
    }

    /** The client asked for the contents: send them, and open the lid for the room. */
    public static void sendContents(GameClient client, InteractionWiredChest chest, Room room) {
        if (client == null || chest == null || room == null) return;
        if (refused(client, chest, room)) return;

        chest.openFor(client.getUser(), room);

        if (chest.chestKind() == ChestStorage.KIND_CURRENCY) {
            client.sendResponse(
                    new ChestCoinsComposer(chest.getId(), chest.getContents().getCoins(), false));
        } else {
            ChestFurniPackets.sendFullChunks(client, chest.getId(), chest.getContents());
        }
    }
}
