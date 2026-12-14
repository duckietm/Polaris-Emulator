package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class GiveHabbiconRconTest {
    private static GiveHabbicon.GiveHabbiconJSON payload() {
        GiveHabbicon.GiveHabbiconJSON json = new GiveHabbicon.GiveHabbiconJSON();
        json.user_id = 1;
        json.habbicon_id = 12;
        return json;
    }

    @Test
    void needsAUserAndAHabbicon() {
        assertNull(GiveHabbicon.check(payload()));

        GiveHabbicon.GiveHabbiconJSON json = payload();
        json.user_id = -1;
        assertEquals("invalid user", GiveHabbicon.check(json));

        json = payload();
        json.habbicon_id = 0;
        assertEquals("invalid habbicon", GiveHabbicon.check(json));
    }

    @Test
    void refusalsOfTheGrantAreNamed() {
        assertEquals("habbicon already owned", GiveHabbicon.refusal(4));
        assertEquals("habbicon not found", GiveHabbicon.refusal(1));
    }
}
