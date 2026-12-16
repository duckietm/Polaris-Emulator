package polaris.messages.incoming.catalog;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * A gift purchase follows the same page rules as a normal one (HC-only pages, never the club gift page), and a badge
 * display gift carries a badge the sender has.
 */
class GiftPageRulesContractTest {
    private static String source() throws Exception {
        return Files.readString(
                Path.of("src/main/java/polaris/messages/incoming/catalog/CatalogBuyItemAsGiftEvent.java"));
    }

    @Test
    void theGiftablePageCheckUsesTheSharedPolicyAndRefusesTheClubGiftPage() throws Exception {
        String source = source();
        int find = source.indexOf("private CatalogItem findGiftableItem(int pageId, int itemId)");
        int check =
                source.indexOf("if (!this.canAccessPage(page) || !page.isVisible() || isClubGiftPage(page)) {", find);

        assertTrue(
                find > -1 && check > find, source.substring(Math.max(0, find), Math.min(source.length(), find + 1500)));
        assertTrue(source.contains("CatalogPageLayouts.club_gift.name()"), "the club gift layout is refused by name");
    }

    @Test
    void aBadgeDisplayGiftIsCheckedAgainstTheSendersBadges() throws Exception {
        String source = source();
        int engrave = source.indexOf("private String engraveExtraData(");
        String body = source.substring(engrave, source.indexOf("return extraData;", engrave));

        assertTrue(body.contains("User sender = this.client.getUser();"), body);
        assertTrue(body.contains("!sender.getInventory().getBadgesComponent().hasBadge(extraData)"), body);
        assertFalse(body.contains("user != null"), "an offline recipient no longer skips the check");
    }
}
