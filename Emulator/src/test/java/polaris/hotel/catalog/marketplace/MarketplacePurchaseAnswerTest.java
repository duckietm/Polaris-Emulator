package polaris.hotel.catalog.marketplace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.Item;

/**
 * An offer its seller had taken back was not answered at all, and the buyer's other buy buttons stayed locked. The
 * price history left limited furni out and dated a sale by the day the offer was put up. Every poster was one furni.
 */
class MarketplacePurchaseAnswerTest {
    private static String source() throws Exception {
        return Files.readString(Path.of("src/main/java/polaris/hotel/catalog/marketplace/MarketPlace.java"))
                .replaceAll("\\s+", " ");
    }

    @Test
    void everyPurchaseIsAnswered() throws Exception {
        String source = source();
        String buy = source.substring(
                source.indexOf("public static void buyItem("), source.indexOf("private static void endPurchase("));

        assertEquals(2, buy.split("SOLD_OUT, offerId\\)", -1).length - 1, "offer gone, item gone");
        assertEquals(3, buy.split("REFRESH, offerId\\)", -1).length - 1, "plugin twice, database failure");
        assertFalse(buy.contains("if (charge == null) return;"), buy);
    }

    @Test
    void theHistoryHasEverySaleOnTheDayItWasMade() throws Exception {
        String source = source();

        assertFalse(source.contains("limited_data = '0:0'"));
        assertTrue(source.contains("GROUP BY DATE(from_unixtime(marketplace_items.sold_timestamp))"));
        assertTrue(source.contains("AND sold_timestamp >= UNIX_TIMESTAMP(CURDATE() - INTERVAL ? DAY)"));
    }

    @Test
    void onlyAPosterHasANumber() {
        Item poster = mock(Item.class);
        when(poster.getName()).thenReturn("poster");
        Item chair = mock(Item.class);
        when(chair.getName()).thenReturn("chair_a");

        assertEquals("42", MarketPlaceOffer.posterNumber(poster, "42"));
        assertEquals("", MarketPlaceOffer.posterNumber(poster, null));
        assertEquals("", MarketPlaceOffer.posterNumber(chair, "1"));
        assertEquals("", MarketPlaceOffer.posterNumber(null, "1"));
    }

    @Test
    void theAnswerToASoldOutPosterIsTheSamePoster() throws Exception {
        assertTrue(source().contains("items_base.item_name <> 'poster' OR items.extra_data ="));
    }
}
