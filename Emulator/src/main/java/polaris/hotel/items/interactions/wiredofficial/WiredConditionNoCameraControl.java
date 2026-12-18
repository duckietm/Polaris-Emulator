package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.hotel.items.Item;

/** wf_cnd_cine_no_camera_control (AIR condition 51): the negative of {@link WiredConditionCameraControlled}. */
public class WiredConditionNoCameraControl extends WiredConditionCameraControlled {
    public static final int CODE = 51;

    public WiredConditionNoCameraControl(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredConditionNoCameraControl(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    int code() {
        return CODE;
    }

    @Override
    boolean negated() {
        return true;
    }
}
