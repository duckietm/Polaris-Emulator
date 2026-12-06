package polaris.hotel.pets;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Where a player's pets stand: each pet placed in a room, with that room, for the inventory's pets page. */
public final class PetLocations {
    public static final int MAX_ENTRIES = 200;

    private static final Logger LOGGER = LoggerFactory.getLogger(PetLocations.class);

    public record Location(int petId, String name, int type, int race, String color, int roomId, String roomName) {}

    private PetLocations() {}

    /** The owner's placed pets, ordered by room name and pet name; empty when the database cannot be read. */
    public static List<Location> load(DataSource dataSource, int ownerId) {
        List<Location> locations = new ArrayList<>();
        if (dataSource == null || ownerId <= 0) return locations;

        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT p.id, p.name, p.type, p.race, p.color, p.room_id, r.name AS room_name"
                                + " FROM users_pets p INNER JOIN rooms r ON r.id = p.room_id"
                                + " WHERE p.user_id = ? AND p.room_id > 0 ORDER BY r.name, p.name, p.id LIMIT ?")) {
            statement.setInt(1, ownerId);
            statement.setInt(2, MAX_ENTRIES);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    locations.add(new Location(
                            set.getInt("id"),
                            set.getString("name"),
                            set.getInt("type"),
                            set.getInt("race"),
                            set.getString("color"),
                            set.getInt("room_id"),
                            set.getString("room_name")));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Could not list the pets of user {}", ownerId, e);
        }

        return locations;
    }
}
