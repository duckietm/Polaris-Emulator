package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.Item;
import polaris.hotel.users.UserItem;

class RoomHeightOnlyStackTest {

    private static UserItem furni(double z, double height) {
        UserItem item = mock(UserItem.class);
        Item base = mock(Item.class);
        when(item.getBaseItem()).thenReturn(base);
        when(item.getZ()).thenReturn(z);
        when(base.getHeight()).thenReturn(height);
        return item;
    }

    @Test
    void aChairOnTheTableIsNotWhatTheTableLandsOn() {
        UserItem floor = furni(0.0, 0.5);
        UserItem table = furni(0.5, 1.0);
        UserItem chair = furni(1.5, 1.0);

        assertSame(floor, RoomItemPlacementService.topItemUnder(table, List.of(floor, table, chair)));
    }

    @Test
    void aFurniOnTheFloorWithSomethingOnItStandsOnNothing() {
        UserItem table = furni(0.0, 1.0);
        UserItem chair = furni(1.0, 1.0);

        assertNull(RoomItemPlacementService.topItemUnder(table, List.of(table, chair)));
    }

    @Test
    void theHighestFurniBelowIsTheOneItStandsOn() {
        UserItem low = furni(0.0, 0.5);
        UserItem high = furni(0.0, 2.0);
        UserItem moving = furni(2.0, 1.0);

        assertSame(high, RoomItemPlacementService.topItemUnder(moving, List.of(low, high, moving)));
    }
}
