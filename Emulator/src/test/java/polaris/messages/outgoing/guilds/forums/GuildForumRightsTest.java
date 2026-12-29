package polaris.messages.outgoing.guilds.forums;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.guilds.Guild;
import polaris.hotel.guilds.GuildMember;
import polaris.hotel.guilds.GuildRank;
import polaris.hotel.guilds.SettingsState;

/** The rights the forum data tells its reader: the same ones the posting and moderating packets are checked with. */
class GuildForumRightsTest {
    private static final int OWNER = 7;
    private static final int READER = 9;

    private final Guild guild = mock(Guild.class);

    private String error(SettingsState setting, int userId, GuildRank rank, boolean staff) {
        when(this.guild.getOwnerId()).thenReturn(OWNER);
        GuildMember member = null;
        if (rank != null) {
            member = mock(GuildMember.class);
            when(member.getRank()).thenReturn(rank);
        }
        return GuildForumDataComposer.permissionError(setting, this.guild, userId, member, staff);
    }

    @Test
    void aWaitingRequestIsNoMembership() {
        assertEquals("not_member", this.error(SettingsState.MEMBERS, READER, GuildRank.REQUESTED, false));
        assertEquals("not_member", this.error(SettingsState.MEMBERS, READER, null, false));
        assertEquals("", this.error(SettingsState.MEMBERS, READER, GuildRank.MEMBER, false));
        assertEquals("", this.error(SettingsState.EVERYONE, READER, null, false));
    }

    @Test
    void adminsAndOwnersAreAskedForByTheirSetting() {
        assertEquals("not_admin", this.error(SettingsState.ADMINS, READER, GuildRank.MEMBER, false));
        assertEquals("", this.error(SettingsState.ADMINS, READER, GuildRank.ADMIN, false));
        assertEquals("not_owner", this.error(SettingsState.OWNER, READER, GuildRank.ADMIN, false));
        assertEquals("", this.error(SettingsState.OWNER, OWNER, GuildRank.OWNER, false));
        assertEquals("", this.error(SettingsState.OWNER, READER, null, true));
    }

    @Test
    void hiddenThreadsFollowTheReader() {
        assertEquals("10,20", GuildForumDataComposer.hiddenStates(false, false));
        assertEquals("20", GuildForumDataComposer.hiddenStates(false, true));
        assertEquals("", GuildForumDataComposer.hiddenStates(true, false));
    }

    @Test
    void onlyHotelStaffIsToldToBeStaff() throws Exception {
        String source = Files.readString(
                Path.of("src/main/java/polaris/messages/outgoing/guilds/forums/GuildForumDataComposer.java"));

        assertTrue(source.contains("this.response.appendBoolean(isStaff);"));
        assertFalse(source.contains("isStaff || isAdmin"));
    }
}
