package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.guilds.GuildMember;
import polaris.hotel.guilds.GuildMembershipStatus;
import polaris.hotel.users.User;

/** Every member of a group walks into the group's room past its doorbell or password; a pending member does not. */
class RoomGroupMemberDoorTest {
    private static final int VISITOR = 9;

    private static User visitor() {
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        when(user.getUserInfo().getId()).thenReturn(VISITOR);
        when(user.getUserInfo().getLoadingRoom()).thenReturn(0);
        return user;
    }

    private static List<String> enter(RoomState state, GuildMembershipStatus status) {
        Room room = mock(Room.class, RETURNS_DEEP_STUBS);
        when(room.getId()).thenReturn(41);
        when(room.getOwnerId()).thenReturn(7);
        when(room.getState()).thenReturn(state);
        when(room.getPassword()).thenReturn("secret");
        when(room.hasGuild()).thenReturn(true);
        when(room.getGuildId()).thenReturn(3);
        GuildMember member = null;
        if (status != null) {
            member = mock(GuildMember.class);
            when(member.getMembershipStatus()).thenReturn(status);
        }
        when(room.gameEnvironment().getGuildManager().getGuildMember(3, VISITOR))
                .thenReturn(member);
        when(room.getGuildRightLevel(org.mockito.ArgumentMatchers.any())).thenReturn(RoomRightLevels.NONE);

        User user = visitor();
        List<String> opened = new ArrayList<>();
        new RoomEntryService(_ -> room, _ -> {}, _ -> {}, _ -> room, (_, _) -> true, (_, _, _, _) -> opened.add("open"))
                .enter(user, 41, "", false, null, false);
        return opened;
    }

    @Test
    void aMemberPassesTheDoorbellAndThePassword() {
        assertTrue(enter(RoomState.LOCKED, GuildMembershipStatus.MEMBER).contains("open"));
        assertTrue(enter(RoomState.PASSWORD, GuildMembershipStatus.MEMBER).contains("open"));
    }

    @Test
    void aStrangerAndAPendingMemberDoNot() {
        assertFalse(enter(RoomState.PASSWORD, null).contains("open"));
        assertFalse(enter(RoomState.PASSWORD, GuildMembershipStatus.PENDING).contains("open"));
        assertFalse(enter(RoomState.INVISIBLE, GuildMembershipStatus.MEMBER).contains("open"));
    }
}
