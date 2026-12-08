package polaris.messages.incoming.rooms.items;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A moodlight colour goes into comma-separated room data, so only #RRGGBB is taken. */
class MoodLightColorFormatTest {
    @Test
    void takesAnyWholeHexColour() {
        assertTrue(MoodLightSaveSettingsEvent.isHexColor("#74F5F5"));
        assertTrue(MoodLightSaveSettingsEvent.isHexColor("#12ab9f"));
        assertTrue(MoodLightSaveSettingsEvent.isHexColor("#000000"));
    }

    @Test
    void thePresetColoursAreWholeHexColours() {
        for (String color : MoodLightSaveSettingsEvent.MOODLIGHT_AVAILABLE_COLORS) {
            assertTrue(MoodLightSaveSettingsEvent.isHexColor(color), color);
        }
    }

    @Test
    void refusesEverythingElse() {
        for (String color :
                new String[] {"", "#", "#FFF", "74F5F5", "#74F5F", "#74F5F5F", "#74F5G5", "#74,5F5", "#74F5F5,2,255"}) {
            assertFalse(MoodLightSaveSettingsEvent.isHexColor(color), color);
        }

        assertFalse(MoodLightSaveSettingsEvent.isHexColor(null));
    }
}
