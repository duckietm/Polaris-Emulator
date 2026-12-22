package polaris.hotel.livecam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LivecamGibberishTest {

    @Test
    void theRealWordsNeverShow() {
        String line = "my password is hunter2 and I live at Mainstreet 12";
        String gibberish = LivecamGibberish.of(line);

        for (String word : line.split(" ")) {
            if (word.length() > 3) {
                assertFalse(gibberish.toLowerCase().contains(word.toLowerCase()), word);
            }
        }
        assertFalse(gibberish.matches(".*\\d.*"), "no numbers");
        assertEquals(line.split(" ").length, gibberish.split(" ").length, "one made-up word per word");
    }

    @Test
    void theSameLineGivesTheSameGibberishAndTheToneStays() {
        assertEquals(LivecamGibberish.of("hello there"), LivecamGibberish.of("hello there"));
        assertNotEquals(LivecamGibberish.of("hello there"), LivecamGibberish.of("goodbye there"));
        assertTrue(LivecamGibberish.of("how are you?").endsWith("?"));
        assertTrue(LivecamGibberish.of("wow!").endsWith("!"));
    }

    @Test
    void emptyAndLongLinesStayShort() {
        assertEquals("...", LivecamGibberish.of(""));
        assertEquals("...", LivecamGibberish.of(null));
        assertEquals("...", LivecamGibberish.of(":) :("));
        assertTrue(LivecamGibberish.of("word ".repeat(200)).length() <= LivecamGibberish.MAX_LENGTH);
        assertTrue(LivecamGibberish.of("a".repeat(500) + "!").length() <= LivecamGibberish.MAX_LENGTH);
    }
}
