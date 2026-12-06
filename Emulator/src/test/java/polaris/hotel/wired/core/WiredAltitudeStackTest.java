package polaris.hotel.wired.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionStackHelper;
import polaris.hotel.users.UserItem;

class WiredAltitudeStackTest {

    private static <T extends UserItem> T furni(Class<T> type, int x, int y, int width, double z, double height) {
        T item = mock(type);
        Item base = mock(Item.class);
        when(item.getBaseItem()).thenReturn(base);
        when(item.getX()).thenReturn((short) x);
        when(item.getY()).thenReturn((short) y);
        when(item.getZ()).thenReturn(z);
        when(base.getWidth()).thenReturn(width);
        when(base.getLength()).thenReturn(1);
        when(base.getHeight()).thenReturn(height);
        return item;
    }

    private static UserItem furni(int x, int y, double z, double height) {
        return furni(UserItem.class, x, y, 1, z, height);
    }

    @Test
    void theWholeTowerOnTheFurniComesAlongLowestFirst() {
        UserItem table = furni(3, 3, 0.0, 1.0);
        UserItem box = furni(3, 3, 1.0, 0.5);
        UserItem lamp = furni(3, 3, 1.5, 2.0);

        assertEquals(List.of(box, lamp), WiredMoveCarryHelper.stackedOn(table, List.of(lamp, table, box)));
    }

    @Test
    void furniFloatingAboveOrStandingBesideStays() {
        UserItem table = furni(3, 3, 0.0, 1.0);
        UserItem floating = furni(3, 3, 4.0, 1.0);
        UserItem beside = furni(4, 3, 1.0, 1.0);
        UserItem under = furni(3, 3, 0.0, 0.0);

        assertEquals(List.of(), WiredMoveCarryHelper.stackedOn(table, List.of(table, floating, beside, under)));
    }

    @Test
    void aWideFurniPartlyOnItComesAlongWithWhatStandsOnIt() {
        UserItem table = furni(3, 3, 0.0, 1.0);
        UserItem plank = furni(UserItem.class, 3, 3, 2, 1.0, 0.5);
        UserItem onTheFarEnd = furni(4, 3, 1.5, 1.0);

        assertEquals(
                List.of(plank, onTheFarEnd), WiredMoveCarryHelper.stackedOn(table, List.of(table, onTheFarEnd, plank)));
    }

    @Test
    void aStackHelperKeepsItsOwnHeight() {
        UserItem table = furni(3, 3, 0.0, 1.0);
        InteractionStackHelper helper = furni(InteractionStackHelper.class, 3, 3, 1, 1.0, 0.0);

        assertEquals(List.of(), WiredMoveCarryHelper.stackedOn(table, List.of(table, helper)));
    }
}
