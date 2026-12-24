package polaris.hotel.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.hotel.items.interactions.InteractionClothing;
import polaris.hotel.items.interactions.InteractionDefault;
import polaris.hotel.items.interactions.InteractionGuildFurni;
import polaris.hotel.items.interactions.InteractionPostIt;
import polaris.hotel.items.interactions.wired.chest.ChestStorage;
import polaris.hotel.items.interactions.wired.chest.InteractionWiredChestFurni;
import polaris.hotel.users.UserItem;

class InventoryCategoryTest {

    private static Item base(String name) {
        Item item = mock(Item.class);
        when(item.getName()).thenReturn(name);
        return item;
    }

    private static UserItem plain(Item base, String extradata) {
        return new InteractionDefault(1, 2, base, extradata, 0, 0);
    }

    @Test
    void namesTellTheOfficialCategory() {
        assertEquals(2, InventoryCategory.ofName("wallpaper"));
        assertEquals(6, InventoryCategory.ofName("poster"));
        assertEquals(13, InventoryCategory.ofName("horse_dye_04"));
        assertEquals(14, InventoryCategory.ofName("horse_hairstyle_2"));
        assertEquals(15, InventoryCategory.ofName("horse_hairdye_04"));
        assertEquals(16, InventoryCategory.ofName("horse_saddle1"));
        assertEquals(20, InventoryCategory.ofName("mnstr_revival"));
        assertEquals(1, InventoryCategory.ofName("horse_stable_fence"));
        assertEquals(1, InventoryCategory.ofName(null));
    }

    @Test
    void interactionsTellTheOfficialCategory() {
        assertEquals(17, InventoryCategory.of(new InteractionGuildFurni(1, 2, base("fball_grp_cote"), "", 0, 0)));
        assertEquals(5, InventoryCategory.of(new InteractionPostIt(1, 2, base("post_it"), "", 0, 0)));
        assertEquals(23, InventoryCategory.of(new InteractionClothing(1, 2, base("clothing_beads"), "", 0, 0)));
        assertEquals(1, InventoryCategory.of(plain(base("chair_norja"), "")));
    }

    @Test
    void onlyTheSamePosterAndGroupStack() {
        Item poster = base("poster");
        assertTrue(InventoryCategory.stacksTogether(plain(poster, "12"), plain(poster, "12")));
        assertFalse(InventoryCategory.stacksTogether(plain(poster, "12"), plain(poster, "13")));

        Item sofa = base("gld_sofa1");
        InteractionGuildFurni first = new InteractionGuildFurni(1, 2, sofa, "", 0, 0);
        InteractionGuildFurni second = new InteractionGuildFurni(3, 2, sofa, "", 0, 0);
        first.setGuildId(5);
        second.setGuildId(6);
        assertFalse(InventoryCategory.stacksTogether(first, second));
        second.setGuildId(5);
        assertTrue(InventoryCategory.stacksTogether(first, second));
    }

    @Test
    void onlyEmptyUnnamedChestsStack() {
        Item chest = base("wf_storage_furni1");
        assertTrue(InventoryCategory.stacksTogether(chest(chest, 0, ""), chest(chest, 0, "")));
        assertFalse(InventoryCategory.stacksTogether(chest(chest, 0, ""), chest(chest, 3, "")));
        assertFalse(InventoryCategory.stacksTogether(chest(chest, 0, "Loot"), chest(chest, 0, "")));
    }

    @Test
    void aMusicDiscCarriesItsSong() {
        Item disc = base("song_disk");
        assertEquals(42, InventoryCategory.extraOf(plain(disc, "Test\n1\n1\n2020\n10\nSong\n42")));
        assertEquals(0, InventoryCategory.extraOf(plain(disc, "")));
    }

    private static UserItem chest(Item base, int stored, String name) {
        InteractionWiredChestFurni chest = mock(InteractionWiredChestFurni.class);
        ChestStorage contents = mock(ChestStorage.class);
        when(chest.getBaseItem()).thenReturn(base);
        when(chest.availableAmount()).thenReturn(stored);
        when(chest.getContents()).thenReturn(contents);
        when(contents.getName()).thenReturn(name);
        return chest;
    }
}
