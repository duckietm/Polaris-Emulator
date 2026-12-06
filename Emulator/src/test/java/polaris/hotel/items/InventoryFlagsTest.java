package polaris.hotel.items;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

class InventoryFlagsTest {

    private static Item item(String name, boolean trade, boolean marketplace, boolean recycle) {
        Item item = mock(Item.class);
        when(item.getName()).thenReturn(name);
        when(item.allowTrade()).thenReturn(trade);
        when(item.allowMarketplace()).thenReturn(marketplace);
        when(item.allowRecyle()).thenReturn(recycle);
        return item;
    }

    @Test
    void onlyTradeableFurniAreSoldOrRecycled() {
        assertTrue(InventoryFlags.sellable(item("chair_norja", true, true, true)));
        assertTrue(InventoryFlags.recyclable(item("chair_norja", true, true, true)));
        assertFalse(InventoryFlags.sellable(item("chair_norja", false, true, true)));
        assertFalse(InventoryFlags.recyclable(item("chair_norja", false, true, true)));
        assertFalse(InventoryFlags.sellable(item("chair_norja", true, false, true)));
        assertFalse(InventoryFlags.recyclable(item("chair_norja", true, true, false)));
    }

    @Test
    void currencyFurniAreNeverSold() {
        for (String name : new String[] {"CF_50_goldbar", "CFC_10_coin_bronze", "PF_100", "DF_5_10"}) {
            assertFalse(InventoryFlags.sellable(item(name, true, true, true)), name);
        }
        assertFalse(InventoryFlags.sellable(null));
    }
}
