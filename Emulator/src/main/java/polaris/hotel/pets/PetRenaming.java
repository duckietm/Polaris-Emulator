package polaris.hotel.pets;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.function.UnaryOperator;
import javax.sql.DataSource;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.messages.outgoing.rooms.pets.RoomPetComposer;
import polaris.messages.outgoing.rooms.users.RoomUserRemoveComposer;

/**
 * Renaming a pet from its info stand (Habbo build 116's {@code rename} button). Only the owner renames, to a name a
 * new pet could be given: within the hotel's length limits, letters and digits only, and unchanged by the word
 * filter. A pet standing in the room is shown under its new name by leaving and coming back, as the room's user
 * list is the only packet that carries a pet's name.
 */
public final class PetRenaming {
    public static final int OK = 0;
    public static final int NAME_TOO_SHORT = 1;
    public static final int NAME_TOO_LONG = 2;
    public static final int INVALID_CHARACTERS = 3;
    public static final int NAME_NOT_ALLOWED = 4;
    public static final int NOT_YOUR_PET = 5;

    private static final Logger LOGGER = LoggerFactory.getLogger(PetRenaming.class);

    private PetRenaming() {}

    /** Why {@code name} (already trimmed) may not be a pet's name, or {@link #OK}. */
    public static int validate(String name, int minLength, int maxLength, UnaryOperator<String> wordFilter) {
        if (name == null || name.length() < minLength) return NAME_TOO_SHORT;
        if (name.length() > maxLength) return NAME_TOO_LONG;
        if (!StringUtils.isAlphanumeric(name)) return INVALID_CHARACTERS;
        if (wordFilter != null && !name.equals(wordFilter.apply(name))) return NAME_NOT_ALLOWED;
        return OK;
    }

    /** The user's pet {@code petId}: standing in {@code room} or in their inventory; null when it is not theirs. */
    public static Pet findOwnPet(User user, Room room, int petId) {
        if (user == null || petId <= 0) return null;

        Pet pet = room != null ? room.getPet(petId) : null;
        if (pet == null && user.getInventory() != null && user.getInventory().getPetsComponent() != null) {
            pet = user.getInventory().getPetsComponent().getPet(petId);
        }

        return (pet != null && pet.getUserId() == user.getUserInfo().getId()) ? pet : null;
    }

    /**
     * Renames the pet when the name is allowed, stores it and shows it in the room it stands in. Returns the result
     * code the client is answered with.
     */
    public static int rename(
            User user,
            Room room,
            int petId,
            String requested,
            int minLength,
            int maxLength,
            UnaryOperator<String> wordFilter,
            DataSource dataSource) {
        Pet pet = findOwnPet(user, room, petId);
        if (pet == null) return NOT_YOUR_PET;

        String name = requested == null ? "" : requested.trim();
        int status = validate(name, minLength, maxLength, wordFilter);
        if (status != OK) return status;

        if (!name.equals(pet.getName())) {
            if (!store(dataSource, pet.getId(), pet.getUserId(), name)) return NAME_NOT_ALLOWED;

            pet.setName(name);
            showUnderNewName(room, pet);
        }

        return OK;
    }

    private static void showUnderNewName(Room room, Pet pet) {
        if (room == null || room.getPet(pet.getId()) != pet || pet.getRoomUnit() == null) return;

        room.sendComposer(new RoomUserRemoveComposer(pet.getRoomUnit()).compose());
        room.sendComposer(new RoomPetComposer(pet).compose());
    }

    static boolean store(DataSource dataSource, int petId, int ownerId, String name) {
        if (dataSource == null) return false;

        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement =
                        connection.prepareStatement("UPDATE users_pets SET name = ? WHERE id = ? AND user_id = ?")) {
            statement.setString(1, name);
            statement.setInt(2, petId);
            statement.setInt(3, ownerId);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.error("Could not rename pet {}", petId, e);
            return false;
        }
    }
}
