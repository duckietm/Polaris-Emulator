package polaris.hotel.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;

class ChestPolicyTest {

    @Test
    void withoutSettingsTheChestsKeepTheirPricesAndNoNewRefusals() {
        try (MockedStatic<WiredPlatform> platform = mockStatic(WiredPlatform.class)) {
            platform.when(WiredPlatform::configuration).thenReturn(null);
            assertEquals(10, ChestPolicy.upgradeCostCredits(10));
            assertEquals(10, ChestPolicy.upgradeCostDiamonds(10));
            assertFalse(ChestPolicy.ownChestsOnly());
            assertFalse(ChestPolicy.refusesOwnersOf(List.of()));
        }
    }

    @Test
    void anUpgradePriceIsNeverNegative() {
        ConfigurationManager configuration = mock(ConfigurationManager.class);
        when(configuration.getInt(eq(ChestPolicy.UPGRADE_COST_CREDITS), anyInt()))
                .thenReturn(-5);
        when(configuration.getInt(eq(ChestPolicy.UPGRADE_COST_DIAMONDS), anyInt()))
                .thenReturn(25);
        try (MockedStatic<WiredPlatform> platform = mockStatic(WiredPlatform.class)) {
            platform.when(WiredPlatform::configuration).thenReturn(configuration);
            assertEquals(0, ChestPolicy.upgradeCostCredits(10));
            assertEquals(25, ChestPolicy.upgradeCostDiamonds(10));
        }
    }

    @Test
    void anOfflineOwnersLockEndsWithItsSanction() {
        assertTrue(ChestPolicy.allowsTrade(true, 0, 100));
        assertFalse(ChestPolicy.allowsTrade(false, 0, 100), "locked without an end");
        assertFalse(ChestPolicy.allowsTrade(false, 200, 100));
        assertTrue(ChestPolicy.allowsTrade(false, 50, 100), "ran out while they were away");
    }
}
