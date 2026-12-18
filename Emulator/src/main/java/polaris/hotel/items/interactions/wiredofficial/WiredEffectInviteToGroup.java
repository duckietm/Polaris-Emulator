package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.guilds.Guild;
import polaris.hotel.guilds.invitations.GroupInvitationManager;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wiredofficial.WiredGroupMembership;
import polaris.hotel.wiredofficial.WiredRuntimeErrors;

/**
 * wf_act_invite_group (AIR action 65): invites the users to the group of int param 0 (one of the room owner's), "by
 * WIRED": inviter 0, from this room, whatever the users' invitation setting. The owner, members and users already
 * invited are skipped silently. At most {@value WiredGroupMembership#MAX_INVITES_PER_RUN} invitations per run; a run
 * that would make more stops there and sends {@code room.error.wired.group_invitation_limit} once. Legacy code 161.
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
        GameEnvironment environment = WiredPlatform.gameEnvironment();
        Guild guild = environment != null && environment.getGuildManager() != null
                ? environment.getGuildManager().getGuild(guildId)
                : null;
        GroupInvitationManager invitations = GroupInvitationManager.current();
        if (guild == null || invitations == null) return;
        List<User> users = this.players(ctx, room);
        invitations.inviteByWired(
                guild,
                users,
                room.getId(),
                WiredGroupMembership.MAX_INVITES_PER_RUN,
                () -> WiredRuntimeErrors.send(room, WiredGroupMembership.INVITATION_LIMIT_ERROR));
    }
}
