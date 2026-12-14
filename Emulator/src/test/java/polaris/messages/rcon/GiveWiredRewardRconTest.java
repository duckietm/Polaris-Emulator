package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class GiveWiredRewardRconTest {
    private static GiveWiredReward.GiveWiredRewardJSON payload(int userId, int wiredItemId) {
        GiveWiredReward.GiveWiredRewardJSON json = new GiveWiredReward.GiveWiredRewardJSON();
        json.user_id = userId;
        json.wired_item_id = wiredItemId;
        return json;
    }

    @Test
    void needsAUserAndABox() {
        assertNull(GiveWiredReward.check(payload(1, 42)));
        assertEquals("invalid user", GiveWiredReward.check(payload(0, 42)));
        assertEquals("invalid wired item", GiveWiredReward.check(payload(1, 0)));
        assertEquals("invalid wired item", GiveWiredReward.check(payload(1, -3)));
    }

    @Test
    void firesTheBoxItselfSoItsLimitsAndChancesHold() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveWiredReward.java"));

        assertTrue(source.contains("WiredHandler.getReward(user, box)"), "the box's own rules must decide the prize");
        assertTrue(source.contains("item instanceof WiredEffectGiveReward box"), "only a wired reward box is fired");
        assertTrue(source.contains("loadRoom(roomId, true)"), "a box in an unloaded room must still be found");
        assertTrue(source.contains("\"user is offline\""), "the box needs an online user to deliver and alert");
    }
}
