package polaris.hotel.wired.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.items.interactions.wired.extra.WiredExtraVariableLevelUpSystem;

/** Level thresholds are built once per configuration and read without walking every level. */
class WiredLevelUpThresholdCacheTest {
    private static WiredExtraVariableLevelUpSystem levelUp(int[] params, String text) {
        WiredExtraVariableLevelUpSystem levelUp =
                new WiredExtraVariableLevelUpSystem(78, 1, mock(Item.class), "", 0, 0);
        levelUp.saveData(new WiredSettings(params, text, new int[0], 0), null);
        return levelUp;
    }

    /** The walk the reads used before: stop at the first threshold above the XP. */
    private static int walk(List<WiredVariableLevelSystemSupport.LevelEntry> entries, int xp) {
        for (int index = 0; index < entries.size(); index++) {
            if (xp < entries.get(index).getRequiredXp()) {
                return index;
            }
        }
        return entries.size();
    }

    @Test
    void theTableIsReusedUntilTheSettingsChange() {
        WiredExtraVariableLevelUpSystem levelUp = levelUp(new int[] {0xFF, 1, 100, 10_000}, "");
        WiredVariableLevelSystemSupport.ThresholdTable first = WiredVariableLevelSystemSupport.thresholdTable(levelUp);
        assertSame(first, WiredVariableLevelSystemSupport.thresholdTable(levelUp));
        assertEquals(10_000, first.entries().size());

        levelUp.saveData(new WiredSettings(new int[] {0xFF, 1, 50, 4}, "", new int[0], 0), null);
        WiredVariableLevelSystemSupport.ThresholdTable changed =
                WiredVariableLevelSystemSupport.thresholdTable(levelUp);
        assertNotSame(first, changed);
        assertEquals(4, changed.entries().size());
        assertEquals(
                3,
                WiredVariableLevelSystemSupport.getDerivedValue(
                        levelUp, WiredExtraVariableLevelUpSystem.SUB_CURRENT_LEVEL, 120));
    }

    @Test
    void theLookupMatchesTheWalkForEveryMode() {
        List<WiredExtraVariableLevelUpSystem> systems = List.of(
                levelUp(new int[] {0xFF, 1, 100, 50}, ""),
                levelUp(new int[] {0xFF, 2, 100, 20, 30}, ""),
                levelUp(new int[] {0xFF, 0}, "1=0\n3=200\n5=150\n8=900"),
                levelUp(new int[] {0xFF, 0}, "1=0\n2=0\n4=300"));
        for (WiredExtraVariableLevelUpSystem levelUp : systems) {
            WiredVariableLevelSystemSupport.ThresholdTable table =
                    WiredVariableLevelSystemSupport.thresholdTable(levelUp);
            for (int xp = 0; xp <= 2_000_000; xp = xp < 2_000 ? xp + 1 : xp * 2) {
                assertEquals(walk(table.entries(), xp), WiredVariableLevelSystemSupport.firstEntryAbove(table, xp));
            }
        }
    }

    @Test
    void addOnsAndVariableBoxesShapeTheDerivedParts() {
        assertTrue(polaris.hotel.rooms.variables.DerivedVariableBoxes.shapesDerivedVariables(
                levelUp(new int[] {0xFF, 1, 100, 3}, "")));
        assertTrue(polaris.hotel.rooms.variables.DerivedVariableBoxes.shapesDerivedVariables(
                mock(polaris.hotel.items.interactions.wired.extra.WiredExtraTimeUtilities.class)));
        assertTrue(polaris.hotel.rooms.variables.DerivedVariableBoxes.shapesDerivedVariables(
                mock(polaris.hotel.items.interactions.wired.extra.WiredExtraUserVariable.class)));
        assertFalse(polaris.hotel.rooms.variables.DerivedVariableBoxes.shapesDerivedVariables(
                mock(polaris.hotel.items.interactions.wired.extra.WiredExtraContextVariable.class)));
    }
}
