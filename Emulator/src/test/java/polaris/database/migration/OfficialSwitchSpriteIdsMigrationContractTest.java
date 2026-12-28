package polaris.database.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The room switches carry the sprite IDs of the official furni data; a hotel's own ID is never touched. */
class OfficialSwitchSpriteIdsMigrationContractTest {
    @Test
    void onlyOurOwnIdsAreReplacedAndNeverOntoAUsedOne() throws Exception {
        String sql = Files.readString(
                Path.of("src/main/resources/db/migration/V20261228110000__official_switch_sprite_ids.sql"));

        assertTrue(sql.contains("'conf_camera_disable' AND b.`sprite_id` = 2000029856"));
        assertTrue(sql.contains("'conf_kickwars_enable' AND b.`sprite_id` = 2000029857"));
        assertTrue(sql.contains("'conf_pet_movement_disable' AND b.`sprite_id` = 2000029858"));
        assertEquals(3, sql.split("AND taken.`id` IS NULL;", -1).length - 1);
    }
}
