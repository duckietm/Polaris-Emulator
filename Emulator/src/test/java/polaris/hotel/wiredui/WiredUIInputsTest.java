package polaris.hotel.wiredui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class WiredUIInputsTest {

    @Test
    void dialogInputs() {
        assertEquals(
                Set.of("primary", "close"),
                WiredUIInputs.inputNames(WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "", "x")));
        WiredUIData warning = WiredUITestSupport.dialog(WiredUIType.WARNING, "", "x");
        warning.hasSecondary = false;
        assertFalse(WiredUIInputs.accepts(warning, "secondary"));
        assertEquals(
                List.of("confirmation.primary", "confirmation.secondary", "confirmation.close"),
                WiredUIInputs.identifiers(WiredUITestSupport.dialog(WiredUIType.CONFIRMATION, "", "x")));
    }

    @Test
    void keyboardInputsFollowWasd() {
        WiredUIData data = WiredUITestSupport.keyboard("", 87, 38, 37, 13, 32, 49);
        assertEquals(
                List.of(
                        "keyboard.key_up",
                        "keyboard.key_left",
                        "keyboard.key_enter",
                        "keyboard.key_space",
                        "keyboard.key_1"),
                WiredUIInputs.identifiers(data));
        assertFalse(WiredUIInputs.accepts(data, "key_w"));
        data.bindWasd = false;
        assertTrue(WiredUIInputs.accepts(data, "key_up"));
        assertTrue(WiredUIInputs.accepts(data, "key_w"));
        assertFalse(WiredUIInputs.accepts(data, "key_down"));
        assertNull(WiredUIKeys.inputName(WiredUIKeys.CHAT_KEY));
    }

    @Test
    void boundWasdKeysAreNoInputsOfTheirOwn() {
        WiredUIData data = WiredUITestSupport.keyboard("", 87, 65, 83, 68, 13);
        assertEquals(List.of("keyboard.key_enter"), WiredUIInputs.identifiers(data));
        for (String name : new String[] {"key_up", "key_left", "key_down", "key_right", "key_w", "key_a"}) {
            assertFalse(WiredUIInputs.accepts(data, name), name);
        }

        data = WiredUITestSupport.keyboard("", 87, 38);
        assertEquals(List.of("keyboard.key_up"), WiredUIInputs.identifiers(data), "W rides on the stored arrow");

        data = WiredUITestSupport.keyboard("", 87, 65);
        data.bindWasd = false;
        assertEquals(List.of("keyboard.key_w", "keyboard.key_a"), WiredUIInputs.identifiers(data));
    }

    @Test
    void cutsceneInputsAreOptionIdsOrPositions() {
        WiredUIData data =
                WiredUITestSupport.cutscene("quiz", new WiredUIOption("yes", "Y"), new WiredUIOption("", "N"));
        assertEquals(List.of("cutscene.quiz.yes", "cutscene.quiz.2"), WiredUIInputs.identifiers(data));
        assertTrue(WiredUIInputs.accepts(data, "2"));
        assertFalse(WiredUIInputs.accepts(data, "close"));
        assertEquals(List.of(), WiredUIInputs.identifiers(WiredUITestSupport.cutscene("", new WiredUIOption("", "N"))));
    }

    @Test
    void triggerListsAreOneToTenWellShapedIdentifiers() {
        assertEquals(
                List.of("confirmation.primary", "keyboard.key_space", "cutscene.quiz.yes"),
                WiredUIInputs.parseTriggerInputs("confirmation.primary\tkeyboard.key_space\tcutscene.quiz.yes"));
        assertNull(WiredUIInputs.parseTriggerInputs(""));
        assertNull(WiredUIInputs.parseTriggerInputs(null));
        assertNull(WiredUIInputs.parseTriggerInputs("warning.primary\twarning.primary"));
        assertNull(WiredUIInputs.parseTriggerInputs("warning.primary\t"));
        assertNull(WiredUIInputs.parseTriggerInputs("keyboard.key_t"), "T opens the chat");
        assertNull(WiredUIInputs.parseTriggerInputs("dialog.primary"));
        assertNull(WiredUIInputs.parseTriggerInputs(String.join(
                "\t",
                List.of(
                        "keyboard.key_a",
                        "keyboard.key_b",
                        "keyboard.key_c",
                        "keyboard.key_d",
                        "keyboard.key_e",
                        "keyboard.key_f",
                        "keyboard.key_g",
                        "keyboard.key_h",
                        "keyboard.key_i",
                        "keyboard.key_j",
                        "keyboard.key_k"))));
    }
}
