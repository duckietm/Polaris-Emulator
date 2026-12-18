package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.hotel.items.Item;

/** wf_cnd_not_user_has_effect (AIR condition 52): the negative of {@link WiredConditionUserHasUserEffect}. */
public class WiredConditionNotUserHasUserEffect extends WiredConditionUserHasUserEffect {
    public static final int CODE = 52;

    public WiredConditionNotUserHasUserEffect(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredConditionNotUserHasUserEffect(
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
