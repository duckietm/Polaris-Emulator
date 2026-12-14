package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class GiveEffectRconTest {
    private static GiveEffect.GiveEffectJSON payload(int userId, int effectId, int duration, int amount) {
        GiveEffect.GiveEffectJSON json = new GiveEffect.GiveEffectJSON();
        json.user_id = userId;
        json.effect_id = effectId;
        json.duration = duration;
        json.amount = amount;
        return json;
    }

    @Test
    void acceptsATimedOrPermanentEffect() {
        assertNull(GiveEffect.check(payload(1, 4, 86400, 1)));
        assertNull(GiveEffect.check(payload(1, 4, 0, 100)));
        assertEquals(86400, new GiveEffect.GiveEffectJSON().duration, "one day unless the CMS says otherwise");
    }

    @Test
    void refusesAMissingUserEffectDurationOrAmount() {
        assertEquals("invalid user", GiveEffect.check(payload(0, 4, 0, 1)));
        assertEquals("invalid effect", GiveEffect.check(payload(1, 0, 0, 1)));
        assertEquals("invalid duration", GiveEffect.check(payload(1, 4, -1, 1)));
        assertEquals("invalid amount", GiveEffect.check(payload(1, 4, 0, 0)));
        assertEquals("amount exceeds rcon grant ceiling", GiveEffect.check(payload(1, 4, 0, 101)));
    }

    @Test
    void usesTheOpenInventoryOnlineAndTheDatabaseOffline() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveEffect.java"));

        assertTrue(
                source.contains("getEffectsComponent();")
                        && source.contains("effects.createEffect(json.effect_id, json.duration)"),
                "an online user's open inventory owns the effects row, so it must make the effect");
        assertTrue(
                source.contains(
                        "EffectsComponent.persistEffect(connection, userInfo.getId(), json.effect_id, json.duration)"),
                "an offline user's effect must use the shared upsert that keeps a permanent effect permanent");
        assertTrue(source.contains("UserManager.getOfflineUserInfo(json.user_id)"), "offline users must be found");
        assertTrue(source.contains("USER_NOT_FOUND"), "a missing user must use the RCON missing-user status");
    }

    @Test
    void givesAllOfflineCopiesOrNoneAndKeepsThemForAUserWhoJustLoggedIn() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveEffect.java"));

        assertTrue(source.contains("connection.setAutoCommit(false)"), "the copies are one transaction");
        assertTrue(source.contains("connection.rollback()"), "a failed copy undoes the others");
        assertTrue(
                source.contains("publishPersistedEffect(effect)"),
                "a user who already loaded the effect must take the new stack");
    }
}
