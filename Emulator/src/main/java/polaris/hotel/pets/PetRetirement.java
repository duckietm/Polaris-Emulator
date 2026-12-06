package polaris.hotel.pets;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.core.ConfigurationManager;

/**
 * Sending an inventory pet to retirement: the pet leaves for good, for a price in credits the hotel sets. Off unless
 * {@value #ENABLED_KEY} is on; {@value #PRICE_KEY} is the price (0 is free). Only a pet in its owner's inventory can
 * retire, never one standing in a room.
 */
public final class PetRetirement {
    public static final int OK = 0;
    public static final int DISABLED = 1;
    public static final int NOT_YOUR_PET = 2;
    public static final int NOT_ENOUGH_CREDITS = 3;
    public static final int FAILED = 4;

    public static final String ENABLED_KEY = "pets.retirement.enabled";
    public static final String PRICE_KEY = "pets.retirement.credits";

    /** The price the client is told: -1 while retirement is off. */
    public static final int NOT_OFFERED = -1;

    private static final Logger LOGGER = LoggerFactory.getLogger(PetRetirement.class);

    private PetRetirement() {}

    /** What retiring a pet costs, or {@link #NOT_OFFERED}. */
    public static int price(ConfigurationManager config) {
        if (config == null || !config.getBoolean(ENABLED_KEY, false)) return NOT_OFFERED;
        return Math.max(0, config.getInt(PRICE_KEY, 0));
    }

    /**
     * Retires pet {@code petId} of {@code ownerId}. The pet is taken out of the inventory first, so a second request for
     * it finds nothing; every refusal after that puts it back, and a failed delete gives the credits back.
     *
     * @param take takes the pet out of the inventory, null when it is not there
     * @param putBack returns a pet that could not retire
     * @param charge takes the price, false when the owner cannot pay
     * @param refund gives the price back
     * @param delete removes the pet's row, false when that failed
     */
    public static int retire(
            int ownerId,
            int petId,
            int price,
            IntFunction<Pet> take,
            Consumer<Pet> putBack,
            IntPredicate charge,
            Consumer<Integer> refund,
            Predicate<Pet> delete) {
        if (price < 0) return DISABLED;

        Pet pet = petId > 0 ? take.apply(petId) : null;
        if (pet == null) return NOT_YOUR_PET;

        if (pet.getUserId() != ownerId) {
            putBack.accept(pet);
            return NOT_YOUR_PET;
        }

        if (price > 0 && !charge.test(price)) {
            putBack.accept(pet);
            return NOT_ENOUGH_CREDITS;
        }

        if (!delete.test(pet)) {
            if (price > 0) refund.accept(price);
            putBack.accept(pet);
            return FAILED;
        }

        return OK;
    }

    /** Deletes the pet's row while it is still its owner's and in no room. */
    public static boolean delete(DataSource dataSource, Pet pet) {
        if (dataSource == null || pet == null) return false;

        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "DELETE FROM users_pets WHERE id = ? AND user_id = ? AND room_id = 0 LIMIT 1")) {
            statement.setInt(1, pet.getId());
            statement.setInt(2, pet.getUserId());
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.error("Could not retire pet {}", pet.getId(), e);
            return false;
        }
    }
}
