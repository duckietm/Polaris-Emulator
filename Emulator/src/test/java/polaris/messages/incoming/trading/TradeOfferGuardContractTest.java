package polaris.messages.incoming.trading;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class TradeOfferGuardContractTest {
    private static String incomingSource(String name) throws Exception {
        return Files.readString(Path.of("src/main/java/polaris/messages/incoming/trading/" + name + ".java"));
    }

    private static String roomTradeSource() throws Exception {
        return Files.readString(Path.of("src/main/java/polaris/hotel/rooms/RoomTrade.java"));
    }

    @Test
    void multipleTradeOfferPacketBoundsClientSuppliedCountBeforeInventoryLookups() throws Exception {
        String source = incomingSource("TradeOfferMultipleItemsEvent");

        int count = source.indexOf("int count = this.packet.readInt()");
        int guard = source.indexOf("count <= 0 || count > RoomTrade.MAX_OFFERED_ITEMS", count);
        int readLoop = source.indexOf("for (int i = 0; i < count; i++)", count);
        int idGuard = source.indexOf("TradeItemIdGuard.arePositiveAndUnique(itemIds)", readLoop);
        int resolveLoop = source.indexOf("for (int itemId : itemIds)", idGuard);
        int lookup = source.indexOf("getUserItem(itemId)", resolveLoop);

        assertTrue(count > -1, "TradeOfferMultipleItemsEvent must read the client supplied count");
        assertTrue(guard > count, "TradeOfferMultipleItemsEvent must validate the count after reading it");
        assertTrue(guard < readLoop, "TradeOfferMultipleItemsEvent must validate the count before reading ids");
        assertTrue(readLoop < idGuard, "TradeOfferMultipleItemsEvent must validate all ids after reading the packet");
        assertTrue(
                idGuard < resolveLoop,
                "TradeOfferMultipleItemsEvent must reject invalid or duplicate ids before resolving inventory");
        assertTrue(resolveLoop < lookup, "TradeOfferMultipleItemsEvent should resolve only a fully validated id list");
        assertTrue(
                source.contains("item == null || !item.getBaseItem().allowTrade()"),
                "TradeOfferMultipleItemsEvent must reject the entire request when an item is missing or not tradable");
    }

    @Test
    void roomTradeEnforcesServerSideOfferedItemCapBeforeInventoryMutation() throws Exception {
        String source = roomTradeSource();

        int constant = source.indexOf("MAX_OFFERED_ITEMS = 1500");
        int singleGuard = source.indexOf("user.getItems().size() >= MAX_OFFERED_ITEMS");
        int multipleGuard = source.indexOf("user.getItems().size() >= MAX_OFFERED_ITEMS", singleGuard + 1);
        int inventoryMutation = source.indexOf("takeUserItemsAtomically(List.of(item))", multipleGuard);

        assertTrue(constant > -1, "RoomTrade must define a server-side offered item cap");
        assertTrue(singleGuard > constant, "RoomTrade.offerItem must enforce the item cap");
        assertTrue(multipleGuard > singleGuard, "RoomTrade.offerMultipleItems must enforce the item cap");
        assertTrue(multipleGuard < inventoryMutation, "RoomTrade must enforce the cap before mutating inventory");
    }
}
