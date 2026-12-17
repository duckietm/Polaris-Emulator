package polaris.hotel.catalog;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.sql.ResultSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import polaris.hotel.pets.PetRace;

/** A catalogue pet used to be stored with any breed number and any colour text the client sent. */
class CatalogPetBreedTest {

    private static PetRace race(int colorOne, int colorTwo) throws Exception {
        Map<String, Object> row = Map.of(
                "race",
                0,
                "color_one",
                colorOne,
                "color_two",
                colorTwo,
                "has_color_one",
                "0",
                "has_color_two",
                "0",
                "club_only",
                "0");
        ResultSet set = (ResultSet) Proxy.newProxyInstance(
                ResultSet.class.getClassLoader(), new Class<?>[] {ResultSet.class}, (_, method, args) -> {
                    Object value = row.get((String) args[0]);
                    return method.getName().equals("getInt") ? (Object) value : String.valueOf(value);
                });
        return new PetRace(set);
    }

    @Test
    void onlyABreedTheShopListsIsSold() throws Exception {
        Set<PetRace> dogs = Set.of(race(1, 0), race(2, 3));

        assertTrue(CatalogManager.isSoldPetBreed(dogs, 1));
        assertTrue(CatalogManager.isSoldPetBreed(dogs, 3));
        assertFalse(CatalogManager.isSoldPetBreed(dogs, 99));
    }

    @Test
    void aTypeWithoutListedBreedsKeepsTheOldBehaviour() {
        assertTrue(CatalogManager.isSoldPetBreed(null, 99));
        assertTrue(CatalogManager.isSoldPetBreed(Set.of(), 99));
    }

    @Test
    void theColourIsSixHexDigits() {
        assertTrue(CatalogManager.isPetColour("FFaa00"));
        assertFalse(CatalogManager.isPetColour("FFFFFF; drop"));
        assertFalse(CatalogManager.isPetColour("FFF"));
        assertFalse(CatalogManager.isPetColour(null));
    }
}
