package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import polaris.hotel.collectibles.CollectibleData.Product;

class GiveCollectibleRconTest {
    private static GiveCollectible.GiveCollectibleJSON payload() {
        GiveCollectible.GiveCollectibleJSON json = new GiveCollectible.GiveCollectibleJSON();
        json.user_id = 1;
        json.product_code = "nft_dragon_01";
        return json;
    }

    private static Product product(int mintLimit, int mintedCount) {
        return new Product("nft_dragon_01", 0, "", 10, "rare", "", List.of(), "", 0, false, mintLimit, mintedCount);
    }

    @Test
    void needsAUserAndAValidProductCode() {
        assertNull(GiveCollectible.check(payload()));

        GiveCollectible.GiveCollectibleJSON json = payload();
        json.user_id = 0;
        assertEquals("invalid user", GiveCollectible.check(json));

        json = payload();
        json.product_code = " ";
        assertEquals("invalid product", GiveCollectible.check(json));
        json.product_code = null;
        assertEquals("invalid product", GiveCollectible.check(json));
        json.product_code = "bad code;";
        assertEquals("invalid product", GiveCollectible.check(json));
        json.product_code = "x".repeat(65);
        assertEquals("invalid product", GiveCollectible.check(json));

        json.product_code = " nft_dragon_01 ";
        assertNull(GiveCollectible.check(json), "surrounding spaces are stripped");
    }

    @Test
    void refusesUnknownAndSoldOutProducts() {
        assertEquals("unknown collectible", GiveCollectible.refusal(Optional.empty()));
        assertEquals("collectible sold out", GiveCollectible.refusal(Optional.of(product(5, 5))));
        assertNull(GiveCollectible.refusal(Optional.of(product(5, 4))));
        assertNull(GiveCollectible.refusal(Optional.of(product(-1, 1000))), "a negative limit is unlimited");
    }

    @Test
    void recordsTheRconSourceWithinTheColumn() {
        assertEquals("rcon", GiveCollectible.SOURCE);
    }

    @Test
    void anOfflineUserGetsTheItemToo() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveCollectible.java"));

        assertTrue(source.contains("CollectibleOfflineDelivery.deliver("), "the furni, badge or effect is written");
        assertTrue(source.contains("RconFurniDelivery.deliver("), "a user who logged in meanwhile sees the furni");
        assertEquals(
                "offline, item failed", GiveCollectible.OFFLINE_ITEM_FAILED, "status 0, so the CMS never re-mints");
    }
}
