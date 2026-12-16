package polaris.hotel.items;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.catalog.layouts.RoomBundleLayout;
import polaris.hotel.permissions.RankLimits;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomManager;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.ISerialize;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.rooms.ForwardToRoomComposer;

public class NewUserGift implements ISerialize {
    private static final Logger LOGGER = LoggerFactory.getLogger(NewUserGift.class);

    private final int id;
    private final Type type;
    private final String imageUrl;
    private Map<String, String> items = new HashMap<>();

    public NewUserGift(ResultSet set) throws SQLException {
        this.id = set.getInt("id");
        this.type = Type.valueOf(set.getString("type").toUpperCase());
        this.imageUrl = set.getString("image");
        this.items.put(
                this.type == Type.ROOM ? "" : set.getString("value"),
                this.type == Type.ROOM ? set.getString("value") : "");
    }

    public NewUserGift(int id, Type type, String imageUrl, Map<String, String> items) {
        this.id = id;
        this.imageUrl = imageUrl;
        this.type = type;
        this.items = items;
    }

    @Override
    public void serialize(ServerMessage message) {
        message.appendString(this.imageUrl);
        message.appendInt(this.items.size());
        for (Map.Entry<String, String> entry : this.items.entrySet()) {
            message.appendString(entry.getKey()); // Item Name
            message.appendString(entry.getValue()); // Extra Info
        }
    }

    public void give(User user) {
        GameEnvironment environment = Emulator.getGameEnvironment();

        if (this.type == Type.ITEM) {
            for (Map.Entry<String, String> set : this.items.entrySet()) {
                Item item = environment.getItemManager().getItem(set.getKey());

                if (item != null) {
                    UserItem createdItem = environment
                            .getItemManager()
                            .createItem(user.getUserInfo().getId(), item, 0, 0, "");

                    if (createdItem != null) {
                        user.addFurniture(createdItem);
                    }
                }
            }
        } else if (this.type == Type.ROOM) {
            this.giveRoom(user, environment.getRoomManager());
        }
    }

    /** The id of the room a room gift copies ({@code nux_gifts.value}), or 0 when it is not a number. */
    int roomToCopy() {
        String value = this.items.values().stream().findFirst().orElse("");
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * Copies the gift's room to the user, the way a room bundle is copied (one transaction: room, furni, custom model,
     * bots), and sends them into it. Nothing is copied over the user's room limit; a missing room is logged.
     */
    void giveRoom(User user, RoomManager rooms) {
        int sourceId = this.roomToCopy();
        Room source = sourceId > 0 ? rooms.loadRoom(sourceId) : null;
        if (source == null) {
            LOGGER.warn("New user gift {} copies room '{}', which does not exist", this.id, this.items.values());
            return;
        }

        if (rooms.countRoomsForUser(user) >= RankLimits.rooms(user)) {
            LOGGER.info(
                    "New user gift {} not given to user {}: they have the most rooms they may have",
                    this.id,
                    user.getUserInfo().getId());
            return;
        }

        int roomId;
        try {
            roomId = RoomBundleLayout.copyRoomTo(
                    source, user.getUserInfo().getId(), user.getUserInfo().getUsername());
        } catch (SQLException e) {
            LOGGER.error(
                    "New user gift {} could not copy room {} for user {}",
                    this.id,
                    sourceId,
                    user.getUserInfo().getId(),
                    e);
            return;
        }

        if (roomId == 0) {
            LOGGER.warn("New user gift {}: room {} was gone before it could be copied", this.id, sourceId);
            return;
        }

        Room copy = rooms.loadRoom(roomId);
        if (copy != null) {
            RoomBundleLayout.copyLookTo(source, copy);
        }

        if (user.getClient() != null) {
            user.getClient().sendResponse(new ForwardToRoomComposer(roomId));
        }
    }

    public int getId() {
        return this.id;
    }

    public Type getType() {
        return this.type;
    }

    public String getImageUrl() {
        return this.imageUrl;
    }

    public Map<String, String> getItems() {
        return this.items;
    }

    public enum Type {
        ITEM,
        ROOM
    }
}
