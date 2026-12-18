package polaris.hotel.items.interactions.wiredui;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.wiredui.WiredUISupport;

/**
 * wf_act_open_ui (AIR action 67): shows the picked Wired UI furni's windows to the users. With the option, a window of
 * the same furni or of the same (non-empty) window group that is already open is closed first; without it, such a
 * window keeps its place and the new one is not opened.
 */
public class WiredEffectOpenUI extends WiredEffectUIBase {
    /** The legacy code, sent to the editor as the official 67. */
    public static final int CODE = 159;

    public WiredEffectOpenUI(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectOpenUI(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    int legacyCode() {
        return CODE;
    }

    @Override
    void apply(Room room, List<User> users, List<InteractionWiredUI> windows, boolean option) {
        WiredUISupport.openWindows(room, users, windows, option);
    }
}
