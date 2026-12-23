package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.guilds.Guild;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wiredofficial.WiredGroupMembership;

/**
 * wf_act_remove_group (AIR action 66): the users leave the group of int param 0 as if they left it themselves (the
 * owner stays); with int param 1 set their pending invitation to the group is cancelled too (AIR "Cancel the group
 * invitation if it exists"). Legacy code 162.
 */
public class WiredEffectRemoveFromGroup extends WiredEffectGroupMembershipBase {
    public static final int LEGACY_CODE = 162;

    public WiredEffectRemoveFromGroup(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectRemoveFromGroup(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    int legacyCode() {
        return LEGACY_CODE;
    }

    @Override
    WiredOfficialBoxState newState() {
        return new WiredOfficialBoxState(new int[] {0, 0}, new int[0], new int[] {WiredSourceUtil.SOURCE_TRIGGER});
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();
        int guildId = this.state().intParam(0);
        if (room == null || guildId <= 0 || !WiredGroupMembership.usable(room, this, guildId)) return;
        GameEnvironment environment = WiredPlatform.gameEnvironment();
        Guild guild = environment != null && environment.getGuildManager() != null
                ? environment.getGuildManager().getGuild(guildId)
                : null;
        if (guild == null) return;
        boolean cancelInvitation = this.state().intParam(1) == 1;
        for (User user : this.players(ctx, room)) {
            WiredGroupMembership.remove(guild, user, cancelInvitation);
        }
    }
}
