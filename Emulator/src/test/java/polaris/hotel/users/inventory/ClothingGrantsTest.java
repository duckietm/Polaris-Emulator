package polaris.hotel.users.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import polaris.hotel.catalog.ClothItem;
import polaris.hotel.users.UserItem;

class ClothingGrantsTest {

    private static ClothItem clothing(int id) {
        ClothItem item = mock(ClothItem.class);
        item.id = id;
        item.setId = new int[] {id * 10};
        return item;
    }

    @Test
    void unlocksEachBoughtClothingTheUserDoesNotOwnYetOnce() {
        UserItem buddy = mock(UserItem.class);
        UserItem secondBuddy = mock(UserItem.class);
        UserItem ownedHat = mock(UserItem.class);
        UserItem chair = mock(UserItem.class);
        ClothItem buddyClothing = clothing(7);
        Map<UserItem, ClothItem> definitions =
                Map.of(buddy, buddyClothing, secondBuddy, buddyClothing, ownedHat, clothing(9));
        Set<Integer> owned = Set.of(9);

        List<UserItem> picked = ClothingGrants.pickUnlockable(
                List.of(chair, buddy, secondBuddy, ownedHat), definitions::get, owned::contains);

        // The chair is no clothing, the hat is owned already and the second buddy stays a (tradeable) furni.
        assertEquals(List.of(buddy), picked);
    }

    @Test
    void unlocksNothingWithoutClothing() {
        assertEquals(
                List.of(), ClothingGrants.pickUnlockable(List.of(mock(UserItem.class)), item -> null, id -> false));
    }
}
