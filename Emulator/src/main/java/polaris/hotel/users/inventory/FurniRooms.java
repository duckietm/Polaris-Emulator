package polaris.hotel.users.inventory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.core.ConfigurationManager;
import polaris.hotel.rooms.Room;

/**
 * The inventory's "furni by room": which rooms hold a player's furni, and taking all of it back from one room. Off
 * unless {@value #ENABLED_KEY} is on.
 */
public final class FurniRooms {
    public static final String ENABLED_KEY = "inventory.furni_by_room.enabled";
    public static final int MAX_ROOMS = 200;

    public static final int OK = 0;
    public static final int DISABLED = 1;
    public static final int NOTHING_THERE = 2;

    private static final Logger LOGGER = LoggerFactory.getLogger(FurniRooms.class);

    public record FurniRoom(int roomId, String roomName, String ownerName, int furniCount) {}

    public record PickUpResult(int code, int count) {}

    private FurniRooms() {}

    public static boolean enabled(ConfigurationManager config) {
        return config != null && config.getBoolean(ENABLED_KEY, false);
    }

    /** The rooms that hold the owner's furni, most furni first; empty when the database cannot be read. */
    public static List<FurniRoom> load(DataSource dataSource, int ownerId) {
        List<FurniRoom> rooms = new ArrayList<>();
        if (dataSource == null || ownerId <= 0) return rooms;

        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement =
                        connection.prepareStatement("SELECT i.room_id, r.name, r.owner_name, COUNT(*) AS furni_count"
                                + " FROM items i INNER JOIN rooms r ON r.id = i.room_id"
                                + " WHERE i.user_id = ? AND i.room_id > 0"
                                + " GROUP BY i.room_id, r.name, r.owner_name"
                                + " ORDER BY furni_count DESC, r.name, i.room_id LIMIT ?")) {
            statement.setInt(1, ownerId);
            statement.setInt(2, MAX_ROOMS);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    rooms.add(new FurniRoom(
                            set.getInt("room_id"),
                            set.getString("name"),
                            set.getString("owner_name"),
                            set.getInt("furni_count")));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Could not list the furni rooms of user {}", ownerId, e);
        }

        return rooms;
    }

    /**
     * Takes all of the owner's furni out of room {@code roomId} (loaded with its furni first). They come back through
     * the room's own pick-up, so the room sees them go and the owner's inventory gets them in one delivery.
     */
    public static PickUpResult pickUp(boolean enabled, int ownerId, int roomId, IntFunction<Room> loadRoom) {
        if (!enabled) return new PickUpResult(DISABLED, 0);
        if (ownerId <= 0 || roomId <= 0) return new PickUpResult(NOTHING_THERE, 0);

        Room room = loadRoom.apply(roomId);
        if (room == null) return new PickUpResult(NOTHING_THERE, 0);

        int count = room.getUserFurniCount(ownerId);
        if (count <= 0) return new PickUpResult(NOTHING_THERE, 0);

        room.ejectUserFurni(ownerId);
        return new PickUpResult(OK, count);
    }
}
