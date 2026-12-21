package polaris.hotel.items.interactions;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.hotel.items.Item;

/**
 * The pet movement disabler ({@code conf_pet_movement_disable}): while it is switched on, pets do not wander around
 * the room on their own (see {@link polaris.hotel.rooms.RoomPetMovementDisableSupport}).
 */
public class InteractionPetMovementDisableControl extends InteractionRemoteSwitchControl {
    public InteractionPetMovementDisableControl(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public InteractionPetMovementDisableControl(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }
}
