package polaris.hotel.items;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.hotel.items.interactions.InteractionArrow;
import polaris.hotel.items.interactions.InteractionTeleport;
import polaris.hotel.items.interactions.InteractionWiredRoomLinker;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;

/**
 * Pairing two of a player's teleports anew (Habbo build 116's {@code relink} button on the furni info stand): both
 * stand in the room the player is in, are theirs (not lent, not temporary), are teleports proper (not room linkers)
 * and are not carrying anyone. Whatever each was paired with before is left unpaired, wherever it is.
 */
public final class TeleportRelinking {
    public static final int SUCCESS = 0;
    public static final int FAILED = 1;

    private static final Logger LOGGER = LoggerFactory.getLogger(TeleportRelinking.class);

    private TeleportRelinking() {}

    /** Whether {@code item} is a teleport the user may pair anew. */
    public static boolean isRelinkableBy(UserItem item, User user) {
        return item instanceof InteractionTeleport
                && !(item instanceof InteractionArrow)
                && !(item instanceof InteractionWiredRoomLinker)
                && user != null
                && item.getUserId() == user.getUserInfo().getId()
                && !item.isTemporary();
    }

    /** Pairs {@code sourceId} with {@code targetId} in {@code room}; {@code activeRooms} are searched for old partners. */
    public static int relink(
            User user, Room room, int sourceId, int targetId, Iterable<Room> activeRooms, DataSource dataSource) {
        if (room == null || dataSource == null || sourceId == targetId) return FAILED;

        UserItem source = room.getUserItem(sourceId);
        UserItem target = room.getUserItem(targetId);
        if (!isRelinkableBy(source, user) || !isRelinkableBy(target, user)) return FAILED;
        if (((InteractionTeleport) source).isInUse() || ((InteractionTeleport) target).isInUse()) return FAILED;

        Set<Integer> oldPartners;
        try (Connection connection = dataSource.getConnection()) {
            boolean autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                oldPartners = partnersOf(connection, sourceId, targetId);
                try (PreparedStatement delete = connection.prepareStatement(
                        "DELETE FROM items_teleports WHERE teleport_one_id IN (?, ?) OR teleport_two_id IN (?, ?)")) {
                    delete.setInt(1, sourceId);
                    delete.setInt(2, targetId);
                    delete.setInt(3, sourceId);
                    delete.setInt(4, targetId);
                    delete.executeUpdate();
                }
                try (PreparedStatement insert = connection.prepareStatement(
                        "INSERT INTO items_teleports (teleport_one_id, teleport_two_id) VALUES (?, ?)")) {
                    insert.setInt(1, sourceId);
                    insert.setInt(2, targetId);
                    insert.executeUpdate();
                }
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(autoCommit);
            }
        } catch (SQLException e) {
            LOGGER.error("Could not relink teleports {} and {}", sourceId, targetId, e);
            return FAILED;
        }

        // A loaded half keeps its partner in memory: the old partners forget theirs, the new pair learn each other.
        oldPartners.remove(sourceId);
        oldPartners.remove(targetId);
        if (activeRooms != null && !oldPartners.isEmpty()) {
            for (Room active : activeRooms) {
                for (int partnerId : oldPartners) {
                    if (active.getUserItem(partnerId) instanceof InteractionTeleport partner) {
                        partner.setTargetId(0);
                        partner.setTargetRoomId(0);
                    }
                }
            }
        }
        pair((InteractionTeleport) source, targetId, room.getId());
        pair((InteractionTeleport) target, sourceId, room.getId());

        return SUCCESS;
    }

    private static void pair(InteractionTeleport teleport, int partnerId, int roomId) {
        teleport.setTargetId(partnerId);
        teleport.setTargetRoomId(roomId);
    }

    private static Set<Integer> partnersOf(Connection connection, int sourceId, int targetId) throws SQLException {
        Set<Integer> partners = new HashSet<>();
        try (PreparedStatement select =
                connection.prepareStatement("SELECT teleport_one_id, teleport_two_id FROM items_teleports"
                        + " WHERE teleport_one_id IN (?, ?) OR teleport_two_id IN (?, ?)")) {
            select.setInt(1, sourceId);
            select.setInt(2, targetId);
            select.setInt(3, sourceId);
            select.setInt(4, targetId);
            try (ResultSet set = select.executeQuery()) {
                while (set.next()) {
                    partners.add(set.getInt("teleport_one_id"));
                    partners.add(set.getInt("teleport_two_id"));
                }
            }
        }
        return partners;
    }
}
