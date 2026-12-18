package polaris.hotel.items.interactions.wiredui;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.wiredui.WiredUISupport;

/**
 * wf_act_close_ui (AIR action 68): closes the users' windows of the picked Wired UI furni; with the option, every
 * window that shares a (non-empty) window group with one of them too. A close by wired does not fire
 * wf_trg_ui_closed.
 */
public class WiredEffectCloseUI extends WiredEffectUIBase {
    /** The legacy code, sent to the editor as the official 68. */
    public static final int CODE = 160;

    public WiredEffectCloseUI(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectCloseUI(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    int legacyCode() {
        return CODE;
    }

    @Override
    void apply(Room room, List<User> users, List<InteractionWiredUI> windows, boolean option) {
        WiredUISupport.closeWindows(room, users, windows, option);
    }
}
