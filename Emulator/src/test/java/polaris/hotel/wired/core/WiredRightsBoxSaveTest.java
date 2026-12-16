package polaris.hotel.wired.core;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * A WIRED editor could save a "give variable @has_rights" box and give themselves lasting room rights; a "remove"
 * box took them from others. Only who manages the room's WIRED settings may save such a box.
 */
class WiredRightsBoxSaveTest {

    @Test
    void bothVariableBoxesAskBeforeSavingRights() throws Exception {
        for (String box : new String[] {"WiredEffectGiveVariable", "WiredEffectRemoveVariable"}) {
            String source = Files.readString(
                    Path.of("src/main/java/polaris/hotel/items/interactions/wired/effects/" + box + ".java"));
            int save = source.indexOf("public boolean saveData(");
            int check = source.indexOf("!room.canManageWiredSettings(gameClient.getUser())", save);

            assertTrue(check > save, box);
            assertTrue(check < source.indexOf("this.internalVariableKey = ", save), box);
        }
    }
}
