package polaris.hotel.pets;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemManager;

/** Breeding finds its seed by the setting or by the official name, before the plants are used up. */
class MonsterplantSeedItemTest {
    @Test
    void theSettingWinsAndTheNameIsTheFallback() {
        ItemManager items = mock(ItemManager.class);
        Item configured = mock(Item.class);
        Item named = mock(Item.class);
        when(items.getItem(9)).thenReturn(configured);
        when(items.getItem("mnstr_seed")).thenReturn(named);

        assertSame(configured, MonsterplantPet.seedItem(items, 9, MonsterplantPet.SEED_ITEM));
        assertSame(named, MonsterplantPet.seedItem(items, 0, MonsterplantPet.SEED_ITEM));
        assertSame(named, MonsterplantPet.seedItem(items, 10, MonsterplantPet.SEED_ITEM));
        assertNull(MonsterplantPet.seedItem(items, 0, MonsterplantPet.RARE_SEED_ITEM));
    }

    @Test
    void theSeedIsFoundBeforeThePlantsAreSpent() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/hotel/pets/MonsterplantPet.java"));
        int breed = source.indexOf("public void breed(");

        assertTrue(
                source.indexOf("if (seedBase == null) {", breed) < source.indexOf("claimBreeding(this, pet)", breed));
    }
}
