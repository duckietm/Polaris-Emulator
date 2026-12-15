package polaris.messages.incoming.crafting;

import polaris.Emulator;
import polaris.hotel.crafting.CraftingRecipe;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.catalog.AlertLimitedSoldOutComposer;
import polaris.messages.outgoing.crafting.CraftingRecipeComposer;

public class CraftingAddRecipeEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        String recipeName = this.packet.readString();
        CraftingRecipe recipe =
                Emulator.getGameEnvironment().getCraftingManager().getRecipe(recipeName);

        // A secret recipe stays secret until it was discovered on the altar, as when crafting it by name: the
        // ingredients of any recipe could be asked for by its name.
        if (recipe != null
                && recipe.isSecret()
                && !this.client.getUser().getUserStats().hasRecipe(recipe.getId())) {
            return;
        }

        if (recipe != null) {
            if (!recipe.canBeCrafted()) {
                this.client.sendResponse(new AlertLimitedSoldOutComposer());
                return;
            }

            this.client.sendResponse(new CraftingRecipeComposer(recipe));
        }
    }
}
