package polaris.hotel.wiredui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class WiredUIWindowsTest {

    private static WiredUIData window(int furniId, String group) {
        return WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, group, "x").withFurniId(furniId);
    }

    private static Map<Integer, String> picks(int furniId, String storedGroup) {
        Map<Integer, String> picks = new LinkedHashMap<>();
        picks.put(furniId, storedGroup);
        return picks;
    }

    @Test
    void oneWindowPerGroupUnlessReplaced() {
        WiredUIWindows windows = new WiredUIWindows();
        assertTrue(windows.open(1, window(10, "quiz"), false).shown());
        // Same group, not replacing: the first window stays, the second is not opened.
        assertEquals(new WiredUIWindows.OpenResult(false, List.of()), windows.open(1, window(11, "quiz"), false));
        assertTrue(windows.isOpen(1, 10));
        assertFalse(windows.isOpen(1, 11));
        // Replacing closes the first.
        assertEquals(new WiredUIWindows.OpenResult(true, List.of(10)), windows.open(1, window(11, "quiz"), true));
        assertFalse(windows.isOpen(1, 10));
        // Windows without a group never clash with each other.
        assertTrue(windows.open(1, window(12, ""), false).shown());
        assertTrue(windows.open(1, window(13, ""), false).shown());
        // The same furni again clashes with itself.
        assertFalse(windows.open(1, window(12, ""), false).shown());
        assertEquals(List.of(12), windows.open(1, window(12, ""), true).closed());
        // Another player is not affected.
        assertTrue(windows.open(2, window(10, "quiz"), false).shown());
    }

    @Test
    void theOpenWindowIsACopyOfWhatWasShown() {
        WiredUIWindows windows = new WiredUIWindows();
        WiredUIData shown = window(10, "a");
        windows.open(1, shown, false);
        shown.windowGroup = "b";
        assertEquals("a", windows.shown(1, 10).windowGroup());
        windows.shown(1, 10).windowGroup = "c";
        assertEquals("a", windows.shown(1, 10).windowGroup());
        assertNull(windows.shown(2, 10));
    }

    @Test
    void closingByFurniAndGroup() {
        WiredUIWindows windows = new WiredUIWindows();
        windows.open(1, window(10, "a"), false);
        windows.open(1, window(11, "b"), false);
        windows.open(1, window(12, ""), false);
        assertEquals(List.of(), windows.close(1, picks(99, "a"), false));
        assertEquals(List.of(10), windows.close(1, picks(99, "a"), true));
        assertEquals(List.of(12), windows.close(1, picks(12, ""), true));
        // The open copy's group wins over the stored one.
        windows.open(1, window(13, "c"), false);
        assertEquals(List.of(13), windows.close(1, picks(13, "b"), true));
        assertTrue(windows.isAnyOpen(1, List.of(99), Set.of("b"), true));
        assertFalse(windows.isAnyOpen(1, List.of(99), Set.of("b"), false));
        assertTrue(windows.closeOne(1, 11));
        assertFalse(windows.closeOne(1, 11));
    }

    @Test
    void forgettingFurniAndUsers() {
        WiredUIWindows windows = new WiredUIWindows();
        windows.open(1, window(10, ""), false);
        windows.open(2, window(10, ""), false);
        windows.open(2, window(11, ""), false);
        assertEquals(List.of(1, 2), windows.forgetFurni(10).stream().sorted().toList());
        assertTrue(windows.isOpen(2, 11));
        windows.forgetUser(2);
        assertTrue(windows.isEmpty());
    }

    @Test
    void inputsAreLimitedPerSecond() {
        WiredUIWindows windows = new WiredUIWindows();
        for (int i = 0; i < WiredUIWindows.INPUTS_PER_WINDOW; i++) {
            assertTrue(windows.tryInput(1, 1_000 + i));
        }
        assertFalse(windows.tryInput(1, 1_999));
        assertTrue(windows.tryInput(2, 1_999), "the limit is per player");
        assertTrue(windows.tryInput(1, 2_000));
    }
}
