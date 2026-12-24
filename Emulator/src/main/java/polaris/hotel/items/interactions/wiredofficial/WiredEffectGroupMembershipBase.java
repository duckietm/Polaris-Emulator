package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.wired.WiredEffectType;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wiredofficial.WiredGroupMembership;
import polaris.messages.incoming.wired.WiredSaveException;

/** The two group membership actions: int param 0 is a group the box's owner owns (0 on a fresh box, which does nothing). */
abstract class WiredEffectGroupMembershipBase extends WiredOfficialEffect {
    WiredEffectGroupMembershipBase(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    WiredEffectGroupMembershipBase(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    /** The box acts on its owner's groups, so nobody else changes it. */
    @Override
    public boolean saveData(WiredSettings settings, GameClient gameClient) throws WiredSaveException {
        User user = gameClient == null ? null : gameClient.getUser();
        if (user != null && user.getUserInfo() != null && user.getUserInfo().getId() != this.getUserId()) {
            throw new WiredSaveRefusedException(WiredGroupMembership.OWNER_ONLY);
        }
        return super.saveData(settings, gameClient);
    }

    @Override
    void validate(WiredSettings settings, Room room) {
        if (!WiredGroupMembership.owns(this.getUserId(), WiredOfficialBoxState.sentInt(settings, 0))) {
            throw new WiredSaveRefusedException(WiredGroupMembership.GROUP_NOT_OWNED);
        }
    }

    @Override
    public WiredEffectType getType() {
        return WiredEffectType.SHOW_MESSAGE;
    }

    /** The players of the user selection this run (bots and pets are skipped). */
    final List<User> players(WiredContext ctx, Room room) {
        List<User> users = new ArrayList<>();
        for (RoomUnit unit : this.state().users(ctx, 0)) {
            User user = room.getUser(unit);
            if (user != null && !users.contains(user)) users.add(user);
        }
        return users;
    }

    @Override
    public boolean requiresTriggeringUser() {
        return this.state().userSource(0) == WiredSourceUtil.SOURCE_TRIGGER;
    }
}
