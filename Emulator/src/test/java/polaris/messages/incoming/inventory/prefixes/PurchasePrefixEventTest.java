package polaris.messages.incoming.inventory.prefixes;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import polaris.hotel.users.customization.UserCustomizationPurchaseService;

class PurchasePrefixEventTest {

    @Test
    void customPrefixShapeRulesRetainLegacyBehavior() {
        assertAll(
                () -> assertFalse(UserCustomizationPurchaseService.containsControlChars("safe prefix")),
                () -> assertTrue(UserCustomizationPurchaseService.containsControlChars("bad\nprefix")),
                () -> assertTrue(UserCustomizationPurchaseService.isValidIcon("star_2.gif")),
                () -> assertFalse(UserCustomizationPurchaseService.isValidIcon("<script>")),
                () -> assertTrue(UserCustomizationPurchaseService.isAllowedFont("pixel")),
                () -> assertFalse(UserCustomizationPurchaseService.isAllowedFont("unknown")),
                () -> assertTrue(UserCustomizationPurchaseService.isAllowedEffect("rainbow")),
                () -> assertFalse(UserCustomizationPurchaseService.isAllowedEffect("unknown")));
    }
}
