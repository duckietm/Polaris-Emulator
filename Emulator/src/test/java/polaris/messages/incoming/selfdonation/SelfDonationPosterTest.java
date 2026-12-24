package polaris.messages.incoming.selfdonation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.hotel.items.Item;

/** The tool sets a poster's picture and nothing else. */
class SelfDonationPosterTest {
    @Test
    void onlyAPosterTakesItsPicture() {
        assertEquals("52", SelfDonationEvent.posterId(named("poster"), " 52 "));
        assertEquals("", SelfDonationEvent.posterId(named("throne"), "1"));
        assertEquals("", SelfDonationEvent.posterId(named("poster"), "1\t2"));
        assertEquals("", SelfDonationEvent.posterId(named("poster"), "x".repeat(21)));
        assertEquals("", SelfDonationEvent.posterId(named("poster"), null));
    }

    private static Item named(String name) {
        Item item = mock(Item.class);
        when(item.getName()).thenReturn(name);
        return item;
    }
}
