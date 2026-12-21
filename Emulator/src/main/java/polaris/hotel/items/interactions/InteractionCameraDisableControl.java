package polaris.hotel.items.interactions;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.hotel.items.Item;

/**
 * The camera disabler ({@code conf_camera_disable}): while it is switched on, nobody can take a photo in the room
 * (AIR {@code ConfigurationItemStates.cameraDisabled}).
 */
public class InteractionCameraDisableControl extends InteractionRemoteSwitchControl {
    public InteractionCameraDisableControl(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public InteractionCameraDisableControl(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }
}
