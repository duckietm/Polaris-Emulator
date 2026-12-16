package polaris.hotel.items.interactions.games.tag;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Skating across rink tiles used to throw the seconds of every tile away, so nobody reached a minute. */
class TagFieldTimeTest {

    @Test
    void secondsCarryOverFromTileToTile() {
        TagFieldTime time = new TagFieldTime();

        int minutes = 0;
        for (int tile = 0; tile < 30; tile++) {
            minutes += time.addSeconds(7, 4);
        }

        assertEquals(2, minutes); // 120 seconds over 30 tiles
        assertEquals(0, time.addSeconds(7, 59));
        assertEquals(1, time.addSeconds(7, 1));
    }

    @Test
    void playersAreCountedApartAndNothingIsCountedForNoTime() {
        TagFieldTime time = new TagFieldTime();

        assertEquals(0, time.addSeconds(1, 50));
        assertEquals(0, time.addSeconds(2, 50));
        assertEquals(0, time.addSeconds(1, 0));
        assertEquals(0, time.addSeconds(1, -5));
        assertEquals(1, time.addSeconds(1, 10));
        assertEquals(3, time.addSeconds(2, 130)); // 50 + 130 seconds
    }
}
