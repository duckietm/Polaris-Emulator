package polaris.hotel.wiredofficial;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The pure parts of the simple official boxes' support: song data, setting lists and membership events. */
class WiredOfficialSupportTest {
    @Test
    void aSongUsesAPackWhenOneOfItsNotesIsASampleOfIt() {
        assertTrue(WiredTraxSounds.songUsesPack("1:19,4;0,2:2:", 3));
        assertFalse(WiredTraxSounds.songUsesPack("1:19,4;0,2:2:", 4));
        assertTrue(WiredTraxSounds.songUsesPack("1:737,2:", 80));
        assertFalse(WiredTraxSounds.songUsesPack("", 80));
        assertFalse(WiredTraxSounds.songUsesPack("1:x,2:", 1));
    }

    @Test
    void settingListsKeepEachIdOnceAndSkipJunk() {
        assertEquals(List.of(4, 9, 0), List.copyOf(WiredUserEffects.parseList("4, 9;x 4,0,-3")));
        assertTrue(WiredUserEffects.parseList(" ").isEmpty());
    }

    @Test
    void membershipEventsNameTheGroupAndChange() {
        assertEquals("group_membership:12:1", WiredGroupMembership.eventText(12, WiredGroupMembership.CHANGE_LEFT));
        assertFalse(WiredGroupMembership.matches(null, 12, 0));
    }

    @Test
    void speechColoursAreZeroToEight() {
        assertTrue(WiredSpeechVisibility.validColor(0));
        assertTrue(WiredSpeechVisibility.validColor(8));
        assertFalse(WiredSpeechVisibility.validColor(9));
        assertFalse(WiredSpeechVisibility.validColor(-1));
    }
}
