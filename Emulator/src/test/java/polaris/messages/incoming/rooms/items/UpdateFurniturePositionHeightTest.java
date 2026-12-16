package polaris.messages.incoming.rooms.items;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.BuildHeightPolicy;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;

/** Packet 10019 carries a height: only those allowed to pick a height may have it honoured. */
class UpdateFurniturePositionHeightTest {

    private final Room room = mock(Room.class);
    private final User user = mock(User.class);

    @Test
    void aRightsHolderWithoutTheBuildHeightRankGetsAStackedMove() {
        when(this.room.hasRights(this.user)).thenReturn(true);
        when(this.user.hasPermission(anyString(), anyBoolean())).thenReturn(false);
        when(this.user.hasPermission(anyString())).thenReturn(false);

        assertFalse(UpdateFurniturePositionEvent.mayChooseHeight(this.room, this.user));
    }

    @Test
    void theBuildHeightRankWithRightsMayChooseIt() {
        when(this.room.hasRights(this.user)).thenReturn(true);
        when(this.user.hasPermission(BuildHeightPolicy.PERMISSION, true)).thenReturn(true);

        assertTrue(UpdateFurniturePositionEvent.mayChooseHeight(this.room, this.user));
    }

    @Test
    void whoMayChangeWiredOrOwnsAnyRoomMayChooseIt() {
        when(this.room.canModifyWired(this.user)).thenReturn(true);
        assertTrue(UpdateFurniturePositionEvent.mayChooseHeight(this.room, this.user));

        User staff = mock(User.class);
        when(staff.hasPermission(Permission.ACC_ANYROOMOWNER)).thenReturn(true);
        assertTrue(UpdateFurniturePositionEvent.mayChooseHeight(this.room, staff));
    }

    @Test
    void theHandlerFallsBackToAStackedMoveAndRefusesAHeightOnlyChange() throws Exception {
        String source = Files.readString(Path.of(
                        "src/main/java/polaris/messages/incoming/rooms/items/UpdateFurniturePositionEvent.java"))
                .replaceAll("\\s+", " ");

        assertTrue(
                source.contains(
                        "if (!mayChooseHeight && tile == oldTile && rotation == item.getRotation()) { this.client.sendResponse(new FloorItemUpdateComposer(item)); return; }"));
        assertTrue(source.contains(": room.moveFurniTo(item, tile, rotation, this.client.getUser(), false, true);"));
    }
}
