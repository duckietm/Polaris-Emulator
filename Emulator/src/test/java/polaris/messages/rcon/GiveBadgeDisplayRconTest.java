package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class GiveBadgeDisplayRconTest {
    private static GiveBadgeDisplay.GiveBadgeDisplayJSON payload() {
        GiveBadgeDisplay.GiveBadgeDisplayJSON json = new GiveBadgeDisplay.GiveBadgeDisplayJSON();
        json.user_id = 1;
        json.badge = "ACH_Login5";
        json.item_name = "badge_display";
        return json;
    }

    @Test
    void needsAUserABadgeAndADisplay() {
        assertNull(GiveBadgeDisplay.check(payload()));

        GiveBadgeDisplay.GiveBadgeDisplayJSON json = payload();
        json.user_id = 0;
        assertEquals("invalid user", GiveBadgeDisplay.check(json));

        json = payload();
        json.badge = "bad code!";
        assertEquals("invalid badge", GiveBadgeDisplay.check(json));
        json.badge = null;
        assertEquals("invalid badge", GiveBadgeDisplay.check(json));

        json = payload();
        json.item_name = " ";
        assertEquals("invalid item", GiveBadgeDisplay.check(json));
        json.itemid = 77;
        assertNull(GiveBadgeDisplay.check(json), "an item id alone is enough");
    }

    @Test
    void engravesAsTheShopDoes() {
        assertEquals(
                "OctaneUser\t5-3-2026\tACH_Login5",
                GiveBadgeDisplay.engraving("OctaneUser", LocalDate.of(2026, 3, 5), "ACH_Login5"));
    }

    @Test
    void onlyGivesBadgeDisplays() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveBadgeDisplay.java"));

        assertTrue(source.contains("InteractionBadgeDisplay.class.isAssignableFrom("));
        assertTrue(source.contains("RconFurniDelivery.deliver("), "an online user sees it at once");
    }
}
