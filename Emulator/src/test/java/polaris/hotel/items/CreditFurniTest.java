package polaris.hotel.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** CFC_ credit furni are redeemable unless the hotel switches that off; CF_ furni always are. */
class CreditFurniTest {
    @Test
    void cfcFurniFollowTheHotelSetting() {
        assertTrue(CreditFurni.isRedeemableCreditName("CF_50_goldbar", true));
        assertTrue(CreditFurni.isRedeemableCreditName("CFC_500_goldbar", true));

        assertTrue(CreditFurni.isRedeemableCreditName("CF_50_goldbar", false));
        assertFalse(CreditFurni.isRedeemableCreditName("CFC_500_goldbar", false));

        assertFalse(CreditFurni.isRedeemableCreditName("chair_norja", true));
        assertFalse(CreditFurni.isRedeemableCreditName(null, true));
    }

    @Test
    void withoutASettingNothingChanges() {
        // No configuration loaded (as in this test): CFC_ furni stay redeemable.
        assertTrue(CreditFurni.cfcRedeemable());
    }

    @Test
    void theThreeRedeemPathsAskTheSameRule() throws Exception {
        for (String path : new String[] {
            "messages/incoming/rooms/items/RedeemItemEvent.java",
            "hotel/commands/RedeemCommand.java",
            "hotel/rooms/RoomTrade.java"
        }) {
            String source = Files.readString(Path.of("src/main/java/polaris/" + path));
            assertTrue(source.contains("CreditFurni.isRedeemableCreditName("), path);
        }
    }

    private static final String NAMES = "ducket;pixel;shell;diamond";
    private static final Map<String, Integer> TYPES = Map.of("ducket", 0, "pixel", 0, "shell", 4, "diamond", 5);

    private static CreditFurni.Redeem named(String name) {
        return CreditFurni.namedCurrency(name, NAMES, currency -> TYPES.getOrDefault(currency, -2));
    }

    @Test
    void anotherNamePaysTheCurrencyAWordAfterTheAmountNames() {
        assertEquals(new CreditFurni.Redeem(CreditFurni.CREDITS, 1000), named("BCL_1000_belcredits"));
        assertEquals(new CreditFurni.Redeem(5, 50), named("XX_50_diamonds"));
        assertEquals(new CreditFurni.Redeem(0, 20), named("XX_20_duckets"));
        assertEquals(new CreditFurni.Redeem(0, 15), named("XX_15_pixel_bag"));
        assertEquals(new CreditFurni.Redeem(4, 10), named("XX_10_gold_shells"));
    }

    @Test
    void aNameWithoutACurrencyWordOrAnAmountPaysNothing() {
        assertNull(named("BCL_500_goldb7r"));
        assertNull(named("BCL_belcredits"));
        assertNull(named("BCL_0_belcredits"));
        assertNull(named("BCL_99999999999_belcredits"));
        assertNull(named("chair_norja"));
        assertNull(named(null));
        // A configured name without a valid type is no currency.
        assertNull(CreditFurni.namedCurrency("XX_10_shells", NAMES, currency -> -2));
    }

    @Test
    void theFixedFormsKeepTheirOwnRules() {
        assertNull(named("CF_50_goldbar"));
        assertNull(named("CFC_100_credits"));
        assertNull(named("PF_20_duckets"));
        assertNull(named("DF_5_10_diamonds"));
    }
}
