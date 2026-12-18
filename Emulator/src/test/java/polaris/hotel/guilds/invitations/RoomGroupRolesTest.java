package polaris.hotel.guilds.invitations;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import polaris.hotel.guilds.Guild;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;

class RoomGroupRolesTest {
    private static User user(int id, Room room, boolean member) {
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        when(user.getUserInfo().getId()).thenReturn(id);
        when(user.getUserInfo().getCurrentRoom()).thenReturn(room);
        when(user.getUserStats().hasGuild(12)).thenReturn(member);
        return user;
    }

    @Test
    void eachUserGetsTheirPlaceInTheRoomsGroupAndTheAdminsAreReadOnce() {
        Room groupRoom = mock(Room.class);
        when(groupRoom.getGuildId()).thenReturn(12);
        Room plainRoom = mock(Room.class);
        Guild guild = mock(Guild.class);
        when(guild.getId()).thenReturn(12);
        when(guild.getOwnerId()).thenReturn(1);
        List<Guild> adminReads = new ArrayList<>();
        RoomGroupRoles roles = new RoomGroupRoles(id -> id == 12 ? guild : null, g -> {
            adminReads.add(g);
            return Set.of(2);
        });

        int[] result = roles.roles(List.of(
                user(1, groupRoom, true),
                user(2, groupRoom, true),
                user(3, groupRoom, true),
                user(4, groupRoom, false),
                user(5, plainRoom, true)));

        assertArrayEquals(
                new int[] {
                    RoomGroupRoles.OWNER,
                    RoomGroupRoles.ADMIN,
                    RoomGroupRoles.MEMBER,
                    RoomGroupRoles.NONE,
                    RoomGroupRoles.NONE
                },
                result);
        assertEquals(1, adminReads.size());
    }
}
