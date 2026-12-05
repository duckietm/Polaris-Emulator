package polaris.hotel.pets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.sql.Connection;
import java.sql.PreparedStatement;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserInventory;
import polaris.hotel.users.inventory.PetsComponent;
import polaris.messages.ServerMessage;

class PetRenamingTest {
    private static final int OWNER = 7;

    private final DataSource dataSource = mock(DataSource.class);
    private final PreparedStatement statement = mock(PreparedStatement.class);
    private final Room room = mock(Room.class);
    private final Pet pet = mock(Pet.class);
    private User owner;

    @BeforeEach
    void setUp() throws Exception {
        Connection connection = mock(Connection.class);
        when(this.dataSource.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(this.statement);
        when(this.statement.executeUpdate()).thenReturn(1);
        when(this.pet.getId()).thenReturn(30);
        when(this.pet.getUserId()).thenReturn(OWNER);
        when(this.pet.getName()).thenReturn("Rex");
        this.owner = user(OWNER);
    }

    private static User user(int id) {
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(id);
        when(user.getUserInfo()).thenReturn(info);
        UserInventory inventory = mock(UserInventory.class);
        when(inventory.getPetsComponent()).thenReturn(mock(PetsComponent.class));
        when(user.getInventory()).thenReturn(inventory);
        return user;
    }

    private int rename(User user, Room room, String name) {
        return PetRenaming.rename(user, room, 30, name, 1, 15, value -> value.replace("bad", "***"), this.dataSource);
    }

    @Test
    void validatesLikeANewPetsName() {
        assertEquals(PetRenaming.NAME_TOO_SHORT, PetRenaming.validate("", 1, 15, null));
        assertEquals(PetRenaming.NAME_TOO_LONG, PetRenaming.validate("abcdefghijklmnop", 1, 15, null));
        assertEquals(PetRenaming.INVALID_CHARACTERS, PetRenaming.validate("Rex!", 1, 15, null));
        assertEquals(PetRenaming.NAME_NOT_ALLOWED, PetRenaming.validate("badboy", 1, 15, v -> v.replace("bad", "*")));
        assertEquals(PetRenaming.OK, PetRenaming.validate("Max2", 1, 15, null));
    }

    @Test
    void theOwnerRenamesAPetInTheRoomAndTheRoomSeesIt() throws Exception {
        when(this.room.getPet(30)).thenReturn(this.pet);
        when(this.pet.getRoomUnit()).thenReturn(mock(RoomUnit.class));
        when(this.pet.getPetData()).thenReturn(mock(PetData.class));
        when(this.pet.getRoom()).thenReturn(this.room);
        when(this.room.getFurniOwnerNames())
                .thenReturn(new Int2ObjectOpenHashMap<>(new int[] {OWNER}, new String[] {"Owner"}));

        assertEquals(PetRenaming.OK, rename(this.owner, this.room, "  Max "));

        verify(this.statement).setString(1, "Max");
        verify(this.pet).setName("Max");
        verify(this.room, times(2)).sendComposer(org.mockito.ArgumentMatchers.<ServerMessage>any());
    }

    @Test
    void aPetInTheInventoryIsRenamedToo() {
        when(this.owner.getInventory().getPetsComponent().getPet(30)).thenReturn(this.pet);

        assertEquals(PetRenaming.OK, rename(this.owner, null, "Max"));
        verify(this.pet).setName("Max");
    }

    @Test
    void someoneElsesPetOrABadNameIsRefusedAndNothingIsStored() throws Exception {
        when(this.room.getPet(30)).thenReturn(this.pet);

        assertEquals(PetRenaming.NOT_YOUR_PET, rename(user(9), this.room, "Max"));
        assertEquals(PetRenaming.NAME_NOT_ALLOWED, rename(this.owner, this.room, "bad"));
        assertEquals(PetRenaming.INVALID_CHARACTERS, rename(this.owner, this.room, "Ma x"));

        verify(this.statement, never()).executeUpdate();
        verify(this.pet, never()).setName(anyString());
    }
}
