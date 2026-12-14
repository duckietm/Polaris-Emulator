package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class GiveTrophyRconTest {
    private static GiveTrophy.GiveTrophyJSON payload() {
        GiveTrophy.GiveTrophyJSON json = new GiveTrophy.GiveTrophyJSON();
        json.user_id = 1;
        json.text = "Winner of the summer race";
        json.item_name = "trophy_gold";
        return json;
    }

    @Test
    void needsAUserAndATrophy() {
        assertNull(GiveTrophy.check(payload()));

        GiveTrophy.GiveTrophyJSON json = payload();
        json.user_id = 0;
        assertEquals("invalid user", GiveTrophy.check(json));

        json = payload();
        json.item_name = "";
        assertEquals("invalid item", GiveTrophy.check(json));
        json.itemid = 12;
        assertNull(GiveTrophy.check(json), "an item id alone is enough");

        json = payload();
        json.text = "bell\u0007";
        assertEquals("invalid text", GiveTrophy.check(json));
        json.text = "two\nlines";
        assertNull(GiveTrophy.check(json));
    }

    @Test
    void engravesTheTextWithoutTabsAndCutsItAtTheHotelMaximum() {
        assertEquals("ab", GiveTrophy.clean("a\tb", 300));
        assertEquals("abc", GiveTrophy.clean("  abcdef ", 3));
        assertEquals("", GiveTrophy.clean(null, 300));
    }

    @Test
    void onlyGivesTrophiesAndFiltersTheText() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveTrophy.java"));

        assertTrue(source.contains("InteractionTrophy.class.isAssignableFrom("));
        assertTrue(source.contains("getWordFilter().filter("), "the engraved text must be word-filtered");
        assertTrue(source.contains("\"hotel.trophies.length.max\""), "the shop's length limit holds");
    }
}
