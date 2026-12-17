package polaris.hotel.catalog.layouts;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.bots.Bot;
import polaris.hotel.catalog.CatalogItem;
import polaris.hotel.items.Item;
import polaris.hotel.items.WebApiBoxSql;
import polaris.hotel.permissions.RankLimits;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomManager;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.generic.alerts.BubbleAlertComposer;
import polaris.messages.outgoing.generic.alerts.BubbleAlertKeys;
import polaris.messages.outgoing.navigator.CanCreateRoomComposer;

public class RoomBundleLayout extends SingleBundle {
    private static final Logger LOGGER = LoggerFactory.getLogger(RoomBundleLayout.class);

    public int roomId;
    public Room room;
    private int lastUpdate = 0;
    private boolean loaded = false;

    public RoomBundleLayout(ResultSet set) throws SQLException {
        super(set);

        this.roomId = set.getInt("room_id");
    }

    @Override
    public void serialize(ServerMessage message) {
        message.appendString("room_bundle");
        message.appendInt(3);
        message.appendString(this.getHeaderImage());
        message.appendString(this.getTeaserImage());
        message.appendString("");
        message.appendInt(4);
        message.appendString(this.getTextOne());
        message.appendString(this.getTextDetails());
        message.appendString(this.getTextTeaser());
        message.appendString(this.getTextTwo());
    }

    @Override
    protected boolean refreshesItemsOnRead() {
        return true;
    }

    @Override
    public Int2ObjectMap<CatalogItem> getCatalogItems() {
        if (Emulator.getIntUnixTimestamp() - this.lastUpdate < 120) {
            this.lastUpdate = Emulator.getIntUnixTimestamp();
            return super.getCatalogItems();
        }

        if (this.room == null) {
            RoomManager roomManager = Emulator.getGameEnvironment().getRoomManager();
            if (this.roomId > 0 && roomManager != null) {
                this.room = roomManager.loadRoom(this.roomId);

                if (this.room != null) this.room.preventUnloading = true;
            } else if (this.roomId <= 0) {
                LOGGER.error("No room id specified for room bundle {}({})", this.getPageName(), this.getId());
            }
        }

        if (this.room == null) {
            return super.getCatalogItems();
        }

        final CatalogItem[] item = {null};

        for (CatalogItem object : super.getCatalogItems().values()) {
            if (object != null) {
                item[0] = object;
                break;
            }
        }

        if (this.room.isPreLoaded()) {
            this.room.loadData();
            this.room.preventUncaching = true;
            this.room.preventUnloading = true;
        }
        if (item[0] != null) {
            item[0].getBundle().clear();

            Map<Item, Integer> items = new HashMap<>();

            for (UserItem i : this.room.getFloorItems()) {
                if (!items.containsKey(i.getBaseItem())) {
                    items.put(i.getBaseItem(), 0);
                }

                items.put(i.getBaseItem(), items.get(i.getBaseItem()) + 1);
            }

            for (UserItem i : this.room.getWallItems()) {
                if (!items.containsKey(i.getBaseItem())) {
                    items.put(i.getBaseItem(), 0);
                }

                items.put(i.getBaseItem(), items.get(i.getBaseItem()) + 1);
            }

            if (!item[0].getExtradata().isEmpty()) {
                items.put(
                        Emulator.getGameEnvironment()
                                .getItemManager()
                                .getItem(Integer.parseInt(item[0].getExtradata())),
                        1);
            }

            StringBuilder data = new StringBuilder();

            for (Map.Entry<Item, Integer> set : items.entrySet()) {
                data.append(set.getKey().getId())
                        .append(":")
                        .append(set.getValue())
                        .append(";");
            }

            item[0].setItemId(data.toString());
            item[0].loadBundle();
        }

        return super.getCatalogItems();
    }

    public void loadItems(Room room) {
        if (this.room != null) {
            this.room.preventUnloading = false;
        }

        this.room = room;
        this.room.preventUnloading = true;
        this.getCatalogItems();
        this.loaded = true;
    }

    public void buyRoom(User user) {
        this.tryBuyRoom(user);
    }

    public void buyRoom(User user, int userId, String userName) {
        this.tryBuyRoom(user, userId, userName);
    }

    /** {@link #tryBuyRoom(Habbo, int, String)} for the buyer's own account. */
    public boolean tryBuyRoom(User user) {
        return this.tryBuyRoom(
                user, user.getUserInfo().getId(), user.getUserInfo().getUsername());
    }

    /** What came of giving a room bundle. */
    public enum RoomBundleGrant {
        /** The copy exists. */
        GIVEN,
        /** The online user already has the most rooms they may have; nothing was written. */
        ROOM_LIMIT,
        /** The bundle's own room does not exist or did not copy; nothing was written. */
        NO_ROOM,
        /** The database refused the copy; the transaction was rolled back. */
        FAILED
    }

    /**
     * Copies the bundle's room to the user and says whether the copy exists. The room, its furni, its custom model and
     * its bots are written in one transaction, so a database error leaves nothing behind; before, each statement was
     * committed on its own and every error was only logged, so the buyer paid for a room that was missing or empty.
     */
    public boolean tryBuyRoom(User user, int userId, String userName) {
        return this.giveRoom(user, userId, userName) == RoomBundleGrant.GIVEN;
    }

    /**
     * As {@link #tryBuyRoom(User, int, String)}, but says why a copy was not made, so a database error is not
     * taken for a refusal. {@code user} is the online user (held to their room limit and told about the room), or
     * null for an offline one; an online user without a connection is not sent anything.
     */
    public RoomBundleGrant giveRoom(User user, int userId, String userName) {
        if (!this.loaded) {
            // A bundle whose room does not exist has nothing to give; loadItems(null) threw on it.
            Room source = Emulator.getGameEnvironment().getRoomManager().loadRoom(this.roomId);
            if (source == null) return RoomBundleGrant.NO_ROOM;
            this.loadItems(source);
        }

        if (user != null) {
            int count = Emulator.getGameEnvironment().getRoomManager().countRoomsForUser(user);
            int max = RankLimits.rooms(user);

            if (count >= max) {
                if (user.getClient() != null) {
                    user.getClient().sendResponse(new CanCreateRoomComposer(count, max));
                }
                return RoomBundleGrant.ROOM_LIMIT;
            }
        }

        if (this.room == null) return RoomBundleGrant.NO_ROOM;

        this.getCatalogItems();
        int roomId;

        try {
            roomId = copyRoomTo(this.room, userId, userName);
        } catch (SQLException e) {
            LOGGER.error("Room bundle {} could not be copied for user {}", this.getId(), userId, e);
            return RoomBundleGrant.FAILED;
        }

        if (roomId == 0) return RoomBundleGrant.NO_ROOM;

        // The copy is committed. A room that does not load now keeps its rows and loads on the next visit; only the
        // wall and floor settings below are skipped. Before, a null room here threw and the buyer was refunded for a
        // room that existed.
        Room r = Emulator.getGameEnvironment().getRoomManager().loadRoom(roomId);
        if (r != null) {
            copyLookTo(this.room, r);
        }

        // The copy exists: an online user without a connection (a bot account, a closing session) is not told,
        // where before the alert threw and the RCON answer said the bundle failed.
        if (user != null && r != null && user.getClient() != null) {
            Map<String, String> keys = new HashMap<>();
            keys.put("ROOMNAME", r.getName());
            keys.put("ROOMID", r.getId() + "");
            keys.put("OWNER", r.getOwnerName());
            keys.put("image", "${image.library.url}/notifications/room_bundle_" + this.getId() + ".png");
            user.getClient().sendResponse(new BubbleAlertComposer(BubbleAlertKeys.PURCHASING_ROOM.key, keys));
        }
        return RoomBundleGrant.GIVEN;
    }

    /**
     * Copies {@code source} to the user: the room, its furni, its custom model and (with {@code bundle.bots.enabled})
     * its bots, in one transaction, so a database error leaves nothing behind. The source and its furni are saved
     * first so the copy has what is in the room now. Returns the new room id, or 0 (nothing written) when the source
     * room row does not exist. Used by room bundles and by the new-user room gift; the caller holds the user to their
     * room limit and loads the copy.
     */
    public static int copyRoomTo(Room source, int userId, String userName) throws SQLException {
        source.save();

        for (UserItem item : source.getFloorItems()) {
            item.run();
        }

        for (UserItem item : source.getWallItems()) {
            item.run();
        }

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            connection.setAutoCommit(false);
            try {
                int roomId = copyRoom(connection, source, userId, userName);
                if (roomId == 0) {
                    connection.rollback();
                    return 0;
                }
                connection.commit();
                return roomId;
            } catch (SQLException | RuntimeException e) {
                // An unchecked error halfway (a bot without a room unit, say) has to undo the copy as well: restoring
                // auto-commit below commits an open transaction, and the purchase refunds on a RuntimeException, so
                // the buyer kept the room and its furni for free.
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    /** Gives a loaded copy the walls, floor and paint of the room it was copied from, and a fresh score. */
    public static void copyLookTo(Room source, Room copy) {
        copy.setWallHeight(source.getWallHeight());
        copy.setFloorSize(source.getFloorSize());
        copy.setWallPaint(source.getWallPaint());
        copy.setFloorPaint(source.getFloorPaint());
        copy.setScore(0);
        copy.setNeedsUpdate(true);
    }

    /** Writes the copy on {@code connection} and returns the new room id, or 0 when the room row was not created. */
    private static int copyRoom(Connection connection, Room source, int userId, String userName) throws SQLException {
        int roomId = 0;
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO rooms (owner_id, owner_name, name, description, model, password, state, users_max, category, paper_floor, paper_wall, paper_landscape, thickness_wall, thickness_floor, moodlight_data, override_model)  (SELECT ?, ?, name, description, model, password, state, users_max, category, paper_floor, paper_wall, paper_landscape, thickness_wall, thickness_floor, moodlight_data, override_model FROM rooms WHERE id = ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, userId);
            statement.setString(2, userName);
            statement.setInt(3, source.getId());
            statement.execute();
            try (ResultSet set = statement.getGeneratedKeys()) {
                if (set.next()) {
                    roomId = set.getInt(1);
                }
            }
        }

        if (roomId == 0) return 0;

        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO items (user_id, room_id, item_id, wall_pos, x, y, z, rot, extra_data, wired_data, limited_data, guild_id, allow_underpass) (SELECT ?, ?, item_id, wall_pos, x, y, z, rot, extra_data, wired_data, ?, ?, allow_underpass FROM items WHERE room_id = ?"
                        + " AND item_id NOT IN (" + WebApiBoxSql.BASE_ITEM_IDS + "))",
                Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, userId);
            statement.setInt(2, roomId);
            statement.setString(3, "0:0");
            statement.setInt(4, 0);
            statement.setInt(5, source.getId());
            statement.execute();
        }

        if (source.hasCustomLayout()) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO room_models_custom (id, name, door_x, door_y, door_dir, heightmap) (SELECT ?, ?, door_x, door_y, door_dir, heightmap FROM room_models_custom WHERE id = ? LIMIT 1)",
                    Statement.RETURN_GENERATED_KEYS)) {
                statement.setInt(1, roomId);
                statement.setString(2, "custom_" + roomId);
                statement.setInt(3, source.getId());
                statement.execute();
            }
        }

        if (Emulator.getConfig().getBoolean("bundle.bots.enabled")) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO bots (user_id, room_id, name, motto, figure, gender, x, y, z, chat_lines, chat_auto, chat_random, chat_delay, dance, type) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                synchronized (source.getCurrentBots()) {
                    statement.setInt(1, userId);
                    statement.setInt(2, roomId);
                    for (Bot bot : source.getCurrentBots().values()) {
                        statement.setString(3, bot.getName());
                        statement.setString(4, bot.getMotto());
                        statement.setString(5, bot.getFigure());
                        statement.setString(6, bot.getGender().name());
                        statement.setInt(7, bot.getRoomUnit().getX());
                        statement.setInt(8, bot.getRoomUnit().getY());
                        statement.setDouble(9, bot.getRoomUnit().getZ());
                        StringBuilder text = new StringBuilder();
                        for (String s : bot.getChatLines()) {
                            text.append(s).append("\r");
                        }
                        statement.setString(10, text.toString());
                        statement.setString(11, bot.isChatAuto() ? "1" : "0");
                        statement.setString(12, bot.isChatRandom() ? "1" : "0");
                        statement.setInt(13, bot.getChatDelay());
                        statement.setInt(14, bot.getRoomUnit().getDanceType().getType());
                        statement.setString(15, bot.getType());
                        statement.addBatch();
                    }
                }
                statement.executeBatch();
            }
        }
        return roomId;
    }
}
