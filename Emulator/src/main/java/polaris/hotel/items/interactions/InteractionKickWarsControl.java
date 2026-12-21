package polaris.hotel.items.interactions;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.hotel.items.Item;

/**
 * The Kick Wars switch ({@code conf_kickwars_enable}): while it is switched on, everybody in the room may kick
 * everybody else (see {@link polaris.hotel.rooms.RoomKickWarsSupport}).
 */
public class InteractionKickWarsControl extends InteractionRemoteSwitchControl {
    public InteractionKickWarsControl(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public InteractionKickWarsControl(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }
}
