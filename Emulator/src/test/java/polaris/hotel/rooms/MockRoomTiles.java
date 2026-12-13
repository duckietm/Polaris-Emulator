package polaris.hotel.rooms;

import static org.mockito.ArgumentMatchers.anyShort;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import polaris.hotel.users.UserItem;

/**
 * Gives a mocked room a layout whose tiles exist everywhere and are the same instance on every lookup, so
 * code that resolves a tile from coordinates and then asks the room for the items on it can be stubbed by
 * position.
 */
public final class MockRoomTiles {
    private MockRoomTiles() {}

    public static RoomLayout install(Room room) {
        RoomLayout layout = mock(RoomLayout.class);
        Map<Integer, RoomTile> tiles = new HashMap<>();
        when(layout.getTile(anyShort(), anyShort())).thenAnswer(call -> {
            short x = call.getArgument(0);
            short y = call.getArgument(1);
            return tiles.computeIfAbsent(
                    (x << 16) | (y & 0xFFFF), key -> new RoomTile(x, y, (short) 0, RoomTileState.OPEN, true));
        });
        when(room.getLayout()).thenReturn(layout);
        return layout;
    }

    public static void itemsAt(Room room, int x, int y, Set<UserItem> items) {
        RoomTile tile = room.getLayout().getTile((short) x, (short) y);
        when(room.getItemsAt(tile)).thenReturn(items);
    }
}
