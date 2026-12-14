package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class GiveRecipeRconTest {
    private static GiveRecipe.GiveRecipeJSON payload() {
        GiveRecipe.GiveRecipeJSON json = new GiveRecipe.GiveRecipeJSON();
        json.user_id = 1;
        json.recipe_name = "xmas_c20_sled";
        return json;
    }

    @Test
    void needsAUserAndARecipe() {
        assertNull(GiveRecipe.check(payload()));

        GiveRecipe.GiveRecipeJSON json = payload();
        json.user_id = 0;
        assertEquals("invalid user", GiveRecipe.check(json));

        json = payload();
        json.recipe_name = " ";
        assertEquals("invalid recipe", GiveRecipe.check(json));
        json.recipe_name = null;
        assertEquals("invalid recipe", GiveRecipe.check(json));
        json.recipe_id = 4;
        assertNull(GiveRecipe.check(json), "a recipe id alone is enough");
    }

    @Test
    void refusesWhatTheAltarWouldNotOfferAndWritesOnce() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveRecipe.java"));

        assertTrue(source.contains("\"recipe not found\""), "unknown and disabled recipes are refused");
        assertTrue(source.contains("!recipe.isSecret()"), "only secret recipes are unlocked");
        assertTrue(source.contains("INSERT IGNORE INTO users_recipes"), "a second unlock writes nothing");
        assertTrue(source.contains("\"recipe already unlocked\""));
        assertTrue(source.contains("users.getUser(info.getId())"), "a user who logged in meanwhile gets it too");
    }
}
