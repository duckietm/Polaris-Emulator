package polaris.database.migration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Chat styles 1028, 10000 and 10001 arrive with the migrations, so a hotel has nothing to run by hand. */
class ChatStylesNewOffersMigrationContractTest {
    private static final Path MIGRATION =
            Path.of("src/main/resources/db/migration/V20261207130000__chat_styles_goldbar_recycled_paintsplatter.sql");

    @Test
    void registersTheThreeStylesAndNoOther() throws Exception {
        String sql = Files.readString(MIGRATION);

        assertTrue(sql.contains("(1028, 'NFT_GOLDBAR'),"));
        assertTrue(sql.contains("(10000, 'RECYCLED'),"));
        assertTrue(sql.contains("(10001, 'PAINTSPLATTER');"));
        // The styles a hotel gives away must not become paid ones.
        assertFalse(sql.contains("'YELLOW'"));
        assertFalse(sql.contains("UPDATE `chat_bubbles`"));
    }

    @Test
    void keepsWhatAHotelAlreadyHas() throws Exception {
        String sql = Files.readString(MIGRATION);

        assertTrue(
                sql.contains("WHERE NOT EXISTS (SELECT 1 FROM `catalog_pages` WHERE `caption_save` = 'chat_styles');"));
        assertTrue(sql.contains("WHERE NOT EXISTS (\n    SELECT 1 FROM `catalog_items` c"));
        assertTrue(sql.contains("IF(`chat_bubbles`.`catalog_item_id` > 0, `chat_bubbles`.`catalog_item_id`,"
                + " VALUES(`catalog_item_id`));"));
        // The client only sells an offer that has have_offer '1'; the flags are quoted for ENUM columns.
        assertTrue(sql.contains("s.`style_id`, -1, '', '1', '0'"));
    }
}
