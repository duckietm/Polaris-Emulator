package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.pets.PetTasks;
import polaris.hotel.pets.RideablePet;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;

/**
 * A room ban only took the user off the room's list: the room stayed their current room (chat, wired and furni
 * still answered there) and a horse they rode stayed taken.
 */
class RoomBanLeavesRoomTest {

    @Test
    void aBannedUserLeavesTheRoomAsThroughTheDoor() {
        Room room = mock(Room.class);
        when(room.getOwnerId()).thenReturn(1);
        UserInfo info = mock(UserInfo.class);
        when(info.getUsername()).thenReturn("visitor");
        when(info.getCurrentRoom()).thenReturn(room);
        User user = mock(User.class);
        when(user.getUserInfo()).thenReturn(info);
        when(user.getClient()).thenReturn(mock(GameClient.class));
        List<User> left = new ArrayList<>();

        RoomModerationService service =
                new RoomModerationService(id -> room, id -> user, id -> null, () -> 100, ban -> {}, (leaving, from) -> {
                    assertEquals(room, from);
                    left.add(leaving);
                });

        service.banUser(null, 7, 50, RoomManager.RoomBanTypes.RWUAM_BAN_USER_HOUR);

        assertEquals(List.of(user), left);
        verify(room, never()).removeUser(org.mockito.ArgumentMatchers.eq(user), anyBoolean());
    }

    @Test
    void aRiderNoLongerInTheRoomStillFreesThePet() {
        UserInfo info = mock(UserInfo.class, org.mockito.Mockito.CALLS_REAL_METHODS);
        RideablePet horse = mock(RideablePet.class);
        Room room = mock(Room.class);
        info.setRiding(horse);
        info.setCurrentRoom(room);

        info.dismountPet(true);

        assertNull(info.getRiding());
        verify(horse).setRider(null);
        verify(horse).setTask(PetTasks.FREE);
    }

    @Test
    void aRiderInNoRoomStillFreesThePet() {
        UserInfo info = mock(UserInfo.class, org.mockito.Mockito.CALLS_REAL_METHODS);
        RideablePet horse = mock(RideablePet.class);
        info.setRiding(horse);

        info.dismountPet(true);

        assertNull(info.getRiding());
        verify(horse).setRider(null);
    }
}
