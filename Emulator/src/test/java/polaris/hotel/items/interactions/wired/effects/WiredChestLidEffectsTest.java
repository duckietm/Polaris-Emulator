package polaris.hotel.items.interactions.wired.effects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.hotel.items.Item;
import polaris.hotel.items.WiredChestLid;
import polaris.hotel.items.interactions.wired.chest.InteractionWiredChestFurni;

/** The wired that changes a furni's state moves a chest's lid, and only when its owner chose that. */
class WiredChestLidEffectsTest {
    private static InteractionWiredChestFurni chest(int appearance) {
        Item base = mock(Item.class);
        when(base.getName()).thenReturn("chest");
        when(base.getStateCount()).thenReturn(1);
        InteractionWiredChestFurni chest = new InteractionWiredChestFurni(1, 2, base, "", 0, 0);
        chest.getContents().setAppearanceState(appearance);
        return chest;
    }

    @Test
    void aLidHandedToWiredHasTwoStatesWhateverItsRowSays() {
        assertTrue(WiredChestLid.isSteeredByWired(chest(3)));
        assertEquals(2, WiredEffectToggleFurni.toggleStateCount(chest(3)));
        assertTrue(WiredEffectToggleRandom.isRandomised(chest(3)));
    }

    @Test
    void anyOtherChestIsStillAWiredBoxToThem() {
        for (int appearance = 0; appearance < 3; appearance++) {
            assertFalse(WiredChestLid.isSteeredByWired(chest(appearance)));
            assertFalse(WiredEffectToggleRandom.isRandomised(chest(appearance)));
        }
    }
}
