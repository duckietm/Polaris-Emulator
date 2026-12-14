package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import polaris.hotel.items.interactions.InteractionDefault;
import polaris.hotel.items.interactions.InteractionObstacle;
import polaris.hotel.items.interactions.InteractionTrophy;
import polaris.hotel.items.interactions.pets.InteractionMonsterPlantSeed;
import polaris.hotel.items.interactions.pets.InteractionPetFood;
import polaris.hotel.items.interactions.pets.InteractionPetToy;

class GivePetItemRconTest {
    private static GivePetItem.GivePetItemJSON payload() {
        GivePetItem.GivePetItemJSON json = new GivePetItem.GivePetItemJSON();
        json.user_id = 1;
        json.item_name = "petfood1";
        return json;
    }

    @Test
    void needsAUserAnItemAndAnAmountUnderTheCeiling() {
        assertNull(GivePetItem.check(payload(), 100));

        GivePetItem.GivePetItemJSON json = payload();
        json.user_id = 0;
        assertEquals("invalid user", GivePetItem.check(json, 100));

        json = payload();
        json.item_name = " ";
        assertEquals("invalid item", GivePetItem.check(json, 100));
        json.itemid = 7;
        assertNull(GivePetItem.check(json, 100), "an item id alone is enough");

        json = payload();
        json.amount = 0;
        assertEquals("invalid amount", GivePetItem.check(json, 100));
        json.amount = 101;
        assertEquals("amount exceeds rcon grant ceiling", GivePetItem.check(json, 100));
    }

    @Test
    void onlyPetFurniCounts() {
        assertTrue(GivePetItem.isPetItem(InteractionPetFood.class));
        assertTrue(GivePetItem.isPetItem(InteractionPetToy.class));
        assertTrue(GivePetItem.isPetItem(InteractionObstacle.class));
        assertTrue(GivePetItem.isPetItem(InteractionMonsterPlantSeed.class));

        assertFalse(GivePetItem.isPetItem(InteractionDefault.class));
        assertFalse(GivePetItem.isPetItem(InteractionTrophy.class));
        assertFalse(GivePetItem.isPetItem(null));
    }
}
