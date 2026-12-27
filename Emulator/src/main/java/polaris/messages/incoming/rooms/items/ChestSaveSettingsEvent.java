package polaris.messages.incoming.rooms.items;

import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.items.interactions.wired.chest.ChestStorage;
import polaris.hotel.items.interactions.wired.chest.InteractionWiredChest;
import polaris.hotel.modtool.WordFilter;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.generic.alerts.UpdateFailedComposer;
import polaris.messages.outgoing.rooms.items.ChestSettingsUpdatedComposer;

/**
 * Save a chest's settings (AIR {@code ChestSettingsUI}): {@code int chestId, string name,
 * string description, bool everyoneCanOpen, bool everyoneCanDonate, int stateMode, int previewMode,
 * int previewAmount, bool wiredEnabled}.
 *
 * <p>The owner's decision only. The Wired upgrade is this save with {@code wiredEnabled} set: it is
 * one way (a chest that answers wired keeps answering), it leaves the chest locked, and a starter
 * chest refuses it. A save that goes through answers {@code ChestSettingsUpdated}; the settings reach
 * the room with the furni. A name or description the hotel's word filter would change is refused with its official
 * text, and nothing is saved.
 */
public class ChestSaveSettingsEvent extends MessageHandler {
    static final int MAX_NAME = 30;
    static final int MAX_DESCRIPTION = 200;
    static final int MAX_STATE_MODE = 3;
    static final String UNACCEPTABLE_NAME = "wiredfurni.error.unacceptable_chest_name";
    static final String UNACCEPTABLE_DESCRIPTION = "wiredfurni.error.unacceptable_chest_desc";

    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        User user = this.client.getUser();
        if (user == null) return;

        Room room = user.getUserInfo().getCurrentRoom();
        if (room == null) return;

        int itemId = BuildersClubItemIds.fromWire(this.currentRoom(), this.packet.readInt());
        String name = this.packet.readString();
        String description = this.packet.readString();
        boolean accessOpen = this.packet.readBoolean();
        boolean accessDonate = this.packet.readBoolean();
        int stateMode = this.packet.readInt();
        int previewMode = this.packet.readInt();
        int previewAmount = this.packet.readInt();
        boolean wiredEnabled = this.packet.readBoolean();

        UserItem item = room.getUserItem(itemId);
        if (!(item instanceof InteractionWiredChest chest)) return;
        if (user.getUserInfo().getId() != chest.getUserId()) return;

        ChestStorage c = chest.getContents();
        if (c.isWiredEnabled() && !wiredEnabled) return;
        if (wiredEnabled && !c.isWiredEnabled() && chest.isStarterChest()) return;
        if (stateMode < 0 || stateMode > MAX_STATE_MODE) return;

        String chestName = bound(name, MAX_NAME);
        String chestDescription = bound(description, MAX_DESCRIPTION);
        String unacceptable = refusalOf(wordFilter(), user, chestName, chestDescription);
        if (unacceptable != null) {
            this.client.sendResponse(new UpdateFailedComposer(unacceptable));
            return;
        }

        synchronized (c) {
            c.setName(chestName);
            c.setDescription(chestDescription);
            c.setAccessOpen(accessOpen);
            c.setAccessDonate(accessDonate);
            c.setAppearanceState(stateMode);
            // A coin chest has no preview; the client sends whatever its hidden controls held.
            if (chest.chestKind() == ChestStorage.KIND_FURNI) c.setPreview(previewMode, previewAmount);
            if (wiredEnabled) c.enableWired();
        }
        chest.persistContents();
        chest.publishSettings(room);

        this.client.sendResponse(new ChestSettingsUpdatedComposer(chest.getId(), false));
    }

    private static WordFilter wordFilter() {
        GameEnvironment environment = WiredPlatform.gameEnvironment();
        return environment == null ? null : environment.getWordFilter();
    }

    /** The official refusal of a text the hotel's word filter changes (as a room's name and description), or null. */
    static String refusalOf(WordFilter filter, User user, String name, String description) {
        if (filter == null) return null;
        if (!filter.filter(name, user).equals(name)) return UNACCEPTABLE_NAME;
        if (!filter.filter(description, user).equals(description)) return UNACCEPTABLE_DESCRIPTION;
        return null;
    }

    private static String bound(String value, int max) {
        if (value == null) return "";
        return value.length() > max ? value.substring(0, max) : value;
    }
}
