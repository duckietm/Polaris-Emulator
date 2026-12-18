package polaris.hotel.items.interactions.wiredui;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.hotel.items.Item;
import polaris.hotel.wired.WiredConditionType;

/**
 * wf_cnd_ui_not_open (AIR condition 50, the negative code of UIIsOpen): wf_cnd_ui_is_open's answer for the same
 * users and quantifier, turned around. With no users it is false, as wf_cnd_ui_is_open is.
 */
public class WiredConditionUINotOpen extends WiredConditionUIIsOpen {
    public static final int CODE = 50;

    public WiredConditionUINotOpen(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredConditionUINotOpen(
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

    @Override
    public WiredConditionType getType() {
        return WiredConditionType.NOT_USER_ATTRIBUTE;
    }
}
