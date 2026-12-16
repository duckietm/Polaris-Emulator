package polaris.hotel.catalog.marketplace;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * A refused purchase answers with the cheapest other offer of the same furni. It was looked up by the
 * furni's own id instead of its base item (so an unrelated furni was offered), counted with COUNT(*)
 * (so a sold out furni got "offer 0"), and offers that were sold, expired or the buyer's own counted.
 */
class MarketplaceCheaperOfferTest {

    private static String source() throws Exception {
        return Files.readString(Path.of("src/main/java/polaris/hotel/catalog/marketplace/MarketPlace.java"))
                .replaceAll("\\s+", " ");
    }

    @Test
    void theBaseItemPicksTheFurni() throws Exception {
        String source = source();

        assertFalse(source.contains("sendErrorMessage(client, set.getInt(\"item_id\")"), source);
        assertTrue(source.contains("sendErrorMessage(client, itemSet.getInt(\"item_id\"), offerId)"), source);
    }

    @Test
    void onlyOffersTheBuyerCanStillBuyAreProposed() throws Exception {
        String source = source();
        int start = source.indexOf("CHEAPER_OFFER_SQL =");
        String query = source.substring(start, source.indexOf("LIMIT 1\";", start));

        assertFalse(query.contains("COUNT("), query);
        assertTrue(query.contains("marketplace_items.state = 1"), query);
        assertTrue(query.contains("marketplace_items.timestamp >= ?"), query);
        assertTrue(query.contains("marketplace_items.id <> ?"), query);
        assertTrue(query.contains("marketplace_items.user_id <> ?"), query);
        assertTrue(source.contains("if (!offerSet.next())"), "no row is sold out");
    }
}
