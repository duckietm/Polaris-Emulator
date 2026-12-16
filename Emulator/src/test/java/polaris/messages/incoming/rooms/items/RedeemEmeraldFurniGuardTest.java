package polaris.messages.incoming.rooms.items;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.hotel.items.interactions.wired.chest.InteractionWiredChest;
import polaris.hotel.users.UserItem;

class RedeemEmeraldFurniGuardTest {
    @Test
    void rentedFurniAndWiredChestsAreNotCashedIn() {
        UserItem rented = mock(UserItem.class);
        when(rented.hasRentPeriod()).thenReturn(true);

        assertFalse(RedeemEmeraldFurniEvent.redeemableKind(rented));
        assertFalse(RedeemEmeraldFurniEvent.redeemableKind(mock(InteractionWiredChest.class)));
    }
}
