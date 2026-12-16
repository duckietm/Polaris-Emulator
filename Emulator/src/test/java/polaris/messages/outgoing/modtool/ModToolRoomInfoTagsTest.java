package polaris.messages.outgoing.modtool;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The mod tool showed an empty tag for a room without tags, and afternoon room visits as morning ones. */
class ModToolRoomInfoTagsTest {

    @Test
    void aRoomWithoutTagsSendsNone() {
        assertArrayEquals(new String[0], ModToolRoomInfoComposer.roomTags(""));
        assertArrayEquals(new String[0], ModToolRoomInfoComposer.roomTags(null));
        assertArrayEquals(new String[] {"fun", "games"}, ModToolRoomInfoComposer.roomTags("fun; ;games;"));
    }

    @Test
    void roomVisitsUseTheTwentyFourHourClock() throws Exception {
        String visits = Files.readString(
                Path.of("src/main/java/polaris/messages/outgoing/modtool/ModToolUserRoomVisitsComposer.java"));

        assertTrue(visits.contains("cal.get(Calendar.HOUR_OF_DAY)"));
        assertTrue(!visits.contains("cal.get(Calendar.HOUR))"));
    }
}
