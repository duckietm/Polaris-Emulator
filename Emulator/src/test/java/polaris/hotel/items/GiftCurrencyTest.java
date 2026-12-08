package polaris.hotel.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class GiftCurrencyTest {

    @Test
    void staffWordsNameTheCurrency() {
        assertEquals(new GiftCurrency(GiftCurrency.CREDITS, 500), GiftCurrency.fromWord("credits:500"));
        assertEquals(new GiftCurrency(GiftCurrency.DUCKETS, 100), GiftCurrency.fromWord("Duckets:100"));
        assertEquals(new GiftCurrency(5, 20), GiftCurrency.fromWord("points:5:20"));
    }

    @Test
    void aFurniIdOrABadAmountIsNoCurrency() {
        assertNull(GiftCurrency.fromWord("1234"));
        assertNull(GiftCurrency.fromWord("credits:0"));
        assertNull(GiftCurrency.fromWord("credits:-5"));
        assertNull(GiftCurrency.fromWord("credits:abc"));
        assertNull(GiftCurrency.fromWord("credits:" + (GiftCurrency.MAX_AMOUNT + 1)));
        assertNull(GiftCurrency.fromWord("points:-3:10"));
        assertNull(GiftCurrency.fromWord(null));
        assertThrows(IllegalArgumentException.class, () -> new GiftCurrency(0, 0));
    }

    @Test
    void theGiftDataEndsWithTheCurrencyAndReadsBack() {
        String data = new GiftCurrency(GiftCurrency.CREDITS, 500).giftData("enjoy");
        String[] fields = data.split("\t");

        assertEquals("0", fields[0], "no furni inside");
        assertEquals("enjoy", fields[4]);
        assertEquals("1", fields[7], "from the hotel: trusted");
        assertEquals(new GiftCurrency(GiftCurrency.CREDITS, 500), GiftCurrency.parse(fields[8]));
        assertEquals(9, new GiftCurrency(0, 5).giftData("").split("\t").length, "an empty message keeps its field");
    }

    @Test
    void otherFieldsAreNoCurrency() {
        assertNull(GiftCurrency.parse("1"));
        assertNull(GiftCurrency.parse("c:1"));
        assertNull(GiftCurrency.parse("c:x:5"));
        assertNull(GiftCurrency.parse("c:-1:0"));
        assertNull(GiftCurrency.parse(null));
    }

    @Test
    void theClientNamesTheGiftByItsProductCode() {
        assertEquals("Credits", new GiftCurrency(GiftCurrency.CREDITS, 1).productCode());
        assertEquals("Duckets", new GiftCurrency(GiftCurrency.DUCKETS, 1).productCode());
        assertEquals("ActivityPoints_5", new GiftCurrency(5, 1).productCode());
        assertEquals("500 Credits", new GiftCurrency(GiftCurrency.CREDITS, 500).describe());
    }
}
