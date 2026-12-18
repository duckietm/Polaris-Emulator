package polaris.messages.outgoing.guilds;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.guilds.Guild;
import polaris.hotel.guilds.invitations.GroupInvitation;
import polaris.hotel.guilds.invitations.GroupInvitationStore;
import polaris.hotel.guilds.invitations.GroupListEntry;
import polaris.hotel.guilds.invitations.GroupSummary;
import polaris.hotel.users.User;
import polaris.messages.ServerMessage;

/** Wire format of the group invitation packets and the invited list of the guild members window. */
class GroupInvitationPacketsTest {
    private static ByteBuf body(ServerMessage message) {
        ByteBuf buffer = message.get();
        buffer.skipBytes(4);
        return buffer;
    }

    private static String string(ByteBuf in) {
        byte[] bytes = new byte[in.readUnsignedShort()];
        in.readBytes(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static final GroupSummary SUMMARY = new GroupSummary(12, "Builders", "We build", "b05", 3, 1, 300);

    private static void summary(ByteBuf in) {
        assertEquals(12, in.readInt());
        assertEquals("Builders", string(in));
        assertEquals("We build", string(in));
        assertEquals("b05", string(in));
        assertEquals(3, in.readInt());
        assertEquals(1, in.readInt());
        assertEquals(300, in.readInt());
    }

    @Test
    void theCountAndSentPacketsAreFlatInts() {
        ByteBuf count = body(new GroupInvitationCountComposer(4).compose());
        assertEquals(1937, count.readShort());
        assertEquals(4, count.readInt());
        assertFalse(count.isReadable());

        ByteBuf sent = body(new GroupInvitationSentComposer(12, 42, 11).compose());
        assertEquals(2326, sent.readShort());
        assertEquals(12, sent.readInt());
        assertEquals(42, sent.readInt());
        assertEquals(11, sent.readInt());
        assertFalse(sent.isReadable());

        ByteBuf settings = body(new GroupInvitationSettingsComposer(0, 1).compose());
        assertEquals(3946, settings.readShort());
        assertEquals(0, settings.readInt());
        assertEquals(1, settings.readInt());
        assertFalse(settings.isReadable());
    }

    @Test
    void theActionResultWritesOnlyWhatItHas() {
        ByteBuf bare = body(new GroupInvitationActionResultComposer(9, 12, 2, 0, false, -1, null).compose());
        assertEquals(2354, bare.readShort());
        assertEquals(9, bare.readInt());
        assertEquals(12, bare.readInt());
        assertEquals(2, bare.readInt());
        assertEquals(0, bare.readInt());
        assertFalse(bare.readBoolean());
        assertFalse(bare.readBoolean());
        assertFalse(bare.readBoolean());
        assertFalse(bare.isReadable());

        ByteBuf full = body(new GroupInvitationActionResultComposer(9, 12, 0, 0, false, 2, SUMMARY).compose());
        full.skipBytes(2 + 16);
        assertFalse(full.readBoolean());
        assertTrue(full.readBoolean());
        assertEquals(2, full.readInt());
        assertTrue(full.readBoolean());
        summary(full);
        assertFalse(full.isReadable());
    }

    @Test
    void theListOfNewestGroupsEndsEachRowWithItsDate() {
        ByteBuf in = body(new GroupListResultComposer(
                        3,
                        0,
                        GroupListEntry.LIST_NEWEST,
                        0,
                        100,
                        "b",
                        1,
                        List.of(new GroupListEntry(SUMMARY, 0, 0, "", 0, "18-12-2026")))
                .compose());
        assertEquals(9501, in.readShort());
        assertEquals(3, in.readInt());
        assertEquals(0, in.readInt());
        assertEquals(5, in.readInt());
        assertEquals(0, in.readInt());
        assertEquals(100, in.readInt());
        assertEquals("b", string(in));
        assertEquals(1, in.readInt());
        assertEquals(1, in.readInt());
        summary(in);
        assertEquals("18-12-2026", string(in));
        assertFalse(in.isReadable());
    }

    @Test
    void theInvitedMembersAreType5WithTheirInvitationId() {
        Guild guild = mock(Guild.class);
        when(guild.getId()).thenReturn(12);
        when(guild.getName()).thenReturn("Builders");
        when(guild.getRoomId()).thenReturn(300);
        when(guild.getBadge()).thenReturn("b05");
        GroupInvitation invitation = new GroupInvitation(9, 12, 42, 0, 300, 0, "");

        ByteBuf in = body(GuildMembersComposer.invited(
                        guild,
                        List.of(new GroupInvitationStore.InvitedMember(invitation, "Ada", "hd-180")),
                        mock(User.class),
                        0,
                        4,
                        "",
                        true,
                        1)
                .compose());
        assertEquals(1200, in.readShort());
        assertEquals(12, in.readInt());
        assertEquals("Builders", string(in));
        assertEquals(300, in.readInt());
        assertEquals("b05", string(in));
        assertEquals(1, in.readInt());
        assertEquals(1, in.readInt());
        assertEquals(5, in.readInt());
        assertEquals(42, in.readInt());
        assertEquals("Ada", string(in));
        assertEquals("hd-180", string(in));
        string(in);
        assertEquals(9, in.readInt());
        assertTrue(in.readBoolean());
        assertEquals(14, in.readInt());
        assertEquals(0, in.readInt());
        assertEquals(4, in.readInt());
        assertEquals("", string(in));
        assertFalse(in.isReadable());
    }
}
