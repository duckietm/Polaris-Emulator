package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.guilds.GuildRank;
import polaris.messages.rcon.GiveGroupMembership.Standing;

class GiveGroupMembershipRconTest {
    private static GiveGroupMembership.GiveGroupMembershipJSON payload(int userId, int groupId) {
        GiveGroupMembership.GiveGroupMembershipJSON json = new GiveGroupMembership.GiveGroupMembershipJSON();
        json.user_id = userId;
        json.group_id = groupId;
        return json;
    }

    @Test
    void needsAUserAndAGroup() {
        assertNull(GiveGroupMembership.check(payload(1, 5)));
        assertEquals("invalid user", GiveGroupMembership.check(payload(0, 5)));
        assertEquals("invalid group", GiveGroupMembership.check(payload(1, 0)));
    }

    @Test
    void readsEveryRankOfTheMembersTable() {
        assertEquals(Standing.ADMIN, GiveGroupMembership.standing(GuildRank.OWNER.type));
        assertEquals(Standing.ADMIN, GiveGroupMembership.standing(GuildRank.ADMIN.type));
        assertEquals(Standing.MEMBER, GiveGroupMembership.standing(GuildRank.MEMBER.type));
        assertEquals(Standing.REQUESTED, GiveGroupMembership.standing(GuildRank.REQUESTED.type));
        assertEquals(Standing.BLOCKED, GiveGroupMembership.standing(GuildRank.DELETED.type));
    }

    @Test
    void joinsOrAcceptsButNeverLetsABlockedUserIn() {
        assertNull(GiveGroupMembership.refusal(Standing.NONE, false));
        assertNull(GiveGroupMembership.refusal(Standing.REQUESTED, false), "a pending request is accepted");
        assertNull(GiveGroupMembership.refusal(Standing.MEMBER, true), "a member can be made admin");
        assertEquals("already a member", GiveGroupMembership.refusal(Standing.MEMBER, false));
        assertEquals("already a member", GiveGroupMembership.refusal(Standing.ADMIN, true));
        assertEquals("user is blocked from this group", GiveGroupMembership.refusal(Standing.BLOCKED, false));
        assertEquals("user is blocked from this group", GiveGroupMembership.refusal(Standing.BLOCKED, true));
    }

    @Test
    void keepsTheHotelsGroupLimitsAndNeverAddsASecondRow() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveGroupMembership.java"));

        assertTrue(source.contains("MAXIMUM_GROUPS_PER_USER = 100"));
        assertTrue(source.contains("MAXIMUM_MEMBERS_PER_GROUP = 50000"));
        assertTrue(
                source.contains("WHERE NOT EXISTS (SELECT 1 FROM guilds_members WHERE guild_id = ? AND user_id = ?)"));
        assertTrue(source.contains("UserManager.getOfflineUserInfo(json.user_id)"), "offline users must be found");
    }
}
