package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wiredofficial.WiredGroupMembership;
import polaris.hotel.wiredofficial.WiredRuntimeErrors;

/**
 * wf_act_invite_group (AIR action 65): invites the users to the group of int param 0, "by WIRED". Legacy code 161.
 *
 * <p>Polaris has no group invitation system yet: the box saves and validates (the group must be the room owner's)
 * but invites nobody. It still keeps to the official limit of {@value WiredGroupMembership#MAX_INVITES_PER_RUN}
 * invitations per run.
 */
public class WiredEffectInviteToGroup extends WiredEffectGroupMembershipBase {
    public static final int LEGACY_CODE = 161;

    public WiredEffectInviteToGroup(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectInviteToGroup(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    int legacyCode() {
        return LEGACY_CODE;
    }

    @Override
    WiredOfficialBoxState newState() {
        return new WiredOfficialBoxState(new int[] {0}, new int[0], new int[] {WiredSourceUtil.SOURCE_TRIGGER});
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();
        int guildId = this.state().intParam(0);
        if (room == null || guildId <= 0 || !WiredGroupMembership.usable(room, guildId)) return;
        List<User> users = this.players(ctx, room);
        if (users.size() > WiredGroupMembership.MAX_INVITES_PER_RUN) {
            WiredRuntimeErrors.send(room, WiredGroupMembership.INVITATION_LIMIT_ERROR);
        }
        // No group invitation system to hand them to (WiredGroupMembership.INVITE_SUPPORTED).
    }
}
