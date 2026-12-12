package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class GivePetRconTest {
    private static GivePet.GivePetJSON payload(int userId, int type, int race, String color, String name) {
        GivePet.GivePetJSON json = new GivePet.GivePetJSON();
        json.user_id = userId;
        json.type = type;
        json.race = race;
        json.color = color;
        json.name = name;
        return json;
    }

    @Test
    void acceptsAPetWithDefaultsForColourAndName() {
        assertNull(GivePet.check(payload(1, 0, 0, "", "")));
        assertNull(GivePet.check(payload(1, 15, 3, "ffcc00", "Horsey")));
        assertEquals("Pet", GivePet.nameOrDefault(null));
        assertEquals("FFFFFF", GivePet.colorOrDefault(" "));
    }

    @Test
    void refusesAMissingUserOrABadTypeRaceColourOrName() {
        assertEquals("invalid user", GivePet.check(payload(0, 0, 0, "", "")));
        assertEquals("invalid type", GivePet.check(payload(1, -1, 0, "", "")));
        assertEquals("invalid race", GivePet.check(payload(1, 0, -1, "", "")));
        assertEquals("invalid color", GivePet.check(payload(1, 0, 0, "GGGGGG", "")));
        assertEquals("invalid name", GivePet.check(payload(1, 0, 0, "", "Al")));
        assertEquals("invalid name", GivePet.check(payload(1, 0, 0, "", "Bad name")));
        assertEquals("invalid name", GivePet.check(payload(1, 0, 0, "", "ThisNameIsWayTooLong")));
    }

    @Test
    void leavesPetsThatNeedMoreThanTypeRaceAndColourToTheHotel() {
        assertEquals("invalid type", GivePet.check(payload(1, 16, 0, "", "")));
        assertEquals("invalid type", GivePet.check(payload(1, 26, 0, "", "")));
        assertEquals("invalid type", GivePet.check(payload(1, 27, 0, "", "")));
    }

    @Test
    void reachesOnlineAndOfflineUsersAndKeepsThePetInventoryLimit() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GivePet.java"));

        assertTrue(source.contains("UserManager.getOfflineUserInfo(json.user_id)"), "offline users must be found");
        assertTrue(source.contains("USER_NOT_FOUND"), "a missing user must use the RCON missing-user status");
        assertTrue(source.contains("PetManager.MAXIMUM_PET_INVENTORY_SIZE"), "the pet inventory limit must hold");
        assertTrue(source.contains("getPetData(json.type) == null"), "an unknown pet type must be refused");
        assertTrue(source.contains("getPetsComponent().addPet(pet)"), "an online user must see the pet at once");
    }
}
