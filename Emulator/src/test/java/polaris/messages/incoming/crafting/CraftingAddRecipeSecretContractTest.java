package polaris.messages.incoming.crafting;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Asking for a recipe by name does not reveal a secret recipe the user has not discovered. */
class CraftingAddRecipeSecretContractTest {

    @Test
    void anUndiscoveredSecretRecipeIsNotSent() throws Exception {
        String source = Files.readString(
                        Path.of("src/main/java/polaris/messages/incoming/crafting/CraftingAddRecipeEvent.java"))
                .replaceAll("\\s+", "");

        int guard = source.indexOf(
                "recipe.isSecret()&&!this.client.getUser().getUserStats().hasRecipe(recipe.getId())){return;}");
        int send = source.indexOf("newCraftingRecipeComposer(recipe)");

        assertTrue(guard > -1, "the secret recipe must be checked");
        assertTrue(send > guard, "the check must come before the recipe is sent");
    }
}
