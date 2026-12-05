package polaris.hotel.items.interactions;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.wired.core.WiredManager;

/** A player switching a wall furni fires State Updated and State Changed, as a floor furni does. */
class WallFurniStateTriggerTest {

    @Test
    void togglingAWallLampFiresTheStateTriggers() throws Exception {
        Item base = mock(Item.class);
        when(base.getType()).thenReturn(FurnitureType.WALL);
        when(base.getStateCount()).thenReturn(2);
        when(base.getCustomParams()).thenReturn("");
        InteractionDefault lamp = spy(new InteractionDefault(1, 1, base, "0", 0, 0));
        Room room = mock(Room.class);
        GameClient client = mock(GameClient.class);
        User user = mock(User.class);
        RoomUnit unit = mock(RoomUnit.class);
        when(client.getUser()).thenReturn(user);
        when(user.getRoomUnit()).thenReturn(unit);
        doReturn(true).when(lamp).canToggle(any(), any());

        try (MockedStatic<WiredManager> wired = mockStatic(WiredManager.class)) {
            lamp.onClick(client, room, new Object[] {0});

            wired.verify(() -> WiredManager.triggerFurniStateChanged(room, unit, lamp));
            wired.verify(() -> WiredManager.triggerFurniStateUpdated(eq(room), eq(unit), eq(lamp), eq(false)));
        }
    }
}
