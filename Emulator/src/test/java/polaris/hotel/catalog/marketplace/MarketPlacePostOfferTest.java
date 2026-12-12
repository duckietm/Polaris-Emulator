package polaris.hotel.catalog.marketplace;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.users.inventory.ItemsComponent;
import polaris.plugin.PluginManager;

class MarketPlacePostOfferTest {
    private final PluginManager plugins = mock(PluginManager.class);
    private final GameClient client = mock(GameClient.class);
    private final User seller = mock(User.class, RETURNS_DEEP_STUBS);
    private final ItemsComponent inventory = mock(ItemsComponent.class);
    private final UserItem item = mock(UserItem.class);
    private MockedStatic<Emulator> emulator;

    @BeforeEach
    void setUp() {
        this.emulator = mockStatic(Emulator.class);
        this.emulator.when(Emulator::getPluginManager).thenReturn(this.plugins);
        when(this.plugins.fireEvent(any())).thenAnswer(call -> call.getArgument(0));
        when(this.client.getUser()).thenReturn(this.seller);
        when(this.seller.getInventory().getItemsComponent()).thenReturn(this.inventory);
    }

    @AfterEach
    void tearDown() {
        this.emulator.close();
    }

    @Test
    void anItemAPluginKeepsInTheInventoryIsNotPutOnSale() {
        when(this.inventory.tryRemoveUserItem(this.item)).thenReturn(false);

        try (MockedConstruction<MarketPlaceOffer> offers = mockConstruction(MarketPlaceOffer.class)) {
            assertFalse(MarketPlace.postOffer(this.client, this.item, 10, false));
            assertTrue(offers.constructed().isEmpty());
        }
    }

    @Test
    void anOfferThatIsNotSavedPutsTheItemBack() {
        when(this.inventory.tryRemoveUserItem(this.item)).thenReturn(true);

        try (MockedConstruction<MarketPlaceOffer> offers = mockConstruction(
                MarketPlaceOffer.class,
                (offer, context) -> when(offer.isPersisted()).thenReturn(false))) {
            assertFalse(MarketPlace.postOffer(this.client, this.item, 10, false));
            verify(this.inventory).addItem(this.item);
        }
    }
}
