package polaris.messages.incoming.catalog.marketplace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.messages.outgoing.catalog.marketplace.MarketplaceSellItemComposer;

class RequestSellItemEventContractTest {
    @Test
    void closedMarketplaceAnswersNotAllowedAndTheCheckIsRateLimited() throws Exception {
        String source = Files.readString(
                Path.of("src/main/java/polaris/messages/incoming/catalog/marketplace/RequestSellItemEvent.java"));

        assertEquals(1, MarketplaceSellItemComposer.ALLOWED);
        assertEquals(2, MarketplaceSellItemComposer.NOT_ALLOWED);
        assertTrue(source.contains("MarketplaceSellItemComposer.NOT_ALLOWED"));
        assertFalse(source.contains("MarketplaceSellItemComposer.NO_TRADE_PASS"));
        assertEquals(6, MarketplaceSellItemComposer.TRADE_LOCKED, "the client's own trade lock text");
        assertTrue(source.contains("MarketplaceSellItemComposer.TRADE_LOCKED"));
        assertEquals(500, SellMultipleItemsEvent.MAXIMUM_ITEMS_PER_OFFER, "the client offers up to 500 at once");
        assertTrue(new RequestSellItemEvent().getRatelimit() > 0);
    }
}
