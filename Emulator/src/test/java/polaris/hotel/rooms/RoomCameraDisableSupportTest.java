package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemInteraction;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.outgoing.rooms.ConfigurationItemStatesComposer;

class RoomCameraDisableSupportTest {

    @Test
    void theCameraStaysOnWithoutASwitchedOnDisabler() {
        Room room = room(Set.of(item("conf_camera_disable", "0"), item("default", "1")));

        assertFalse(RoomCameraDisableSupport.isCameraDisabled(room));
        assertFalse(new ConfigurationItemStatesComposer(room, mock(User.class)).isCameraDisabled());
    }

    @Test
    void aSwitchedOnDisablerTurnsTheCameraOffForEveryone() {
        Room room = room(Set.of(item("conf_camera_disable", "1")));

        assertTrue(RoomCameraDisableSupport.isCameraDisabled(room));
        assertTrue(new ConfigurationItemStatesComposer(room, mock(User.class)).isCameraDisabled());
    }

    @Test
    void onlyTheDisablerCounts() {
        assertTrue(RoomCameraDisableSupport.isControllerItem(item("CONF_CAMERA_DISABLE", "0")));
        assertFalse(RoomCameraDisableSupport.isControllerItem(item("conf_chooser_disable", "1")));
        assertFalse(RoomCameraDisableSupport.isControllerItem(null));
        assertFalse(RoomCameraDisableSupport.isCameraDisabled(null));
    }

    @Test
    void theFourFlagConstructorKeepsTheCameraOn() {
        assertFalse(new ConfigurationItemStatesComposer(true, true, true, true).isCameraDisabled());
    }

    @Test
    void theStatesEndWithTheDroppedFlagAndTheCameraFlag() throws Exception {
        String source = Files.readString(
                Path.of("src/main/java/polaris/messages/outgoing/rooms/ConfigurationItemStatesComposer.java"),
                StandardCharsets.UTF_8);
        int invisible = source.indexOf("appendBoolean(this.invisibleFurni)");
        int dropped = source.indexOf("appendBoolean(false)");
        int camera = source.indexOf("appendBoolean(this.cameraDisabled)");

        assertTrue(invisible > 0 && invisible < dropped && dropped < camera);
    }

    @Test
    void aRoomPhotoIsRefusedWhileTheCameraIsOff() throws Exception {
        String source = Files.readString(
                Path.of("src/main/java/polaris/messages/incoming/camera/CameraRoomPictureEvent.java"),
                StandardCharsets.UTF_8);
        int check = source.indexOf("RoomCameraDisableSupport.isCameraDisabled(room)");
        int quota = source.indexOf("CameraQuota.markAttempt(");

        // Refused before the cooldown starts, so turning the camera back on lets the user shoot at once.
        assertTrue(check > 0 && check < quota);
    }

    private static Room room(Set<UserItem> floorItems) {
        Room room = mock(Room.class);
        when(room.getFloorItems()).thenReturn(floorItems);
        return room;
    }

    private static UserItem item(String interactionName, String extradata) {
        UserItem item = mock(UserItem.class);
        Item baseItem = mock(Item.class);
        when(item.getBaseItem()).thenReturn(baseItem);
        when(item.getExtradata()).thenReturn(extradata);
        when(baseItem.getType()).thenReturn(FurnitureType.FLOOR);
        when(baseItem.getInteractionType()).thenReturn(new ItemInteraction(interactionName, UserItem.class));
        return item;
    }
}
