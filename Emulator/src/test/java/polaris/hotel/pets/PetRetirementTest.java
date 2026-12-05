package polaris.hotel.pets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import polaris.core.ConfigurationManager;

class PetRetirementTest {
    private static final int OWNER = 7;

    private final Map<Integer, Pet> inventory = new HashMap<>();
    private final List<Integer> refunds = new ArrayList<>();
    private int balance;
    private boolean deleteWorks;

    @BeforeEach
    void setUp() {
        this.inventory.put(30, pet(30, OWNER));
        this.inventory.put(31, pet(31, 99));
        this.balance = 10;
        this.deleteWorks = true;
    }

    private static Pet pet(int id, int owner) {
        Pet pet = mock(Pet.class);
        when(pet.getId()).thenReturn(id);
        when(pet.getUserId()).thenReturn(owner);
        return pet;
    }

    private int retire(int petId, int price) {
        return PetRetirement.retire(
                OWNER,
                petId,
                price,
                this.inventory::remove,
                pet -> this.inventory.put(pet.getId(), pet),
                credits -> {
                    if (this.balance < credits) return false;
                    this.balance -= credits;
                    return true;
                },
                credits -> {
                    this.refunds.add(credits);
                    this.balance += credits;
                },
                pet -> this.deleteWorks);
    }

    @Test
    void retiresAnOwnInventoryPetForItsPrice() {
        assertEquals(PetRetirement.OK, retire(30, 4));
        assertFalse(this.inventory.containsKey(30));
        assertEquals(6, this.balance);
        assertEquals(PetRetirement.NOT_YOUR_PET, retire(30, 4), "a second request finds no pet");
    }

    @Test
    void refusesWhileOffForOthersPetsAndWithoutCredits() {
        assertEquals(PetRetirement.DISABLED, retire(30, PetRetirement.NOT_OFFERED));
        assertEquals(PetRetirement.NOT_YOUR_PET, retire(31, 0));
        assertTrue(this.inventory.containsKey(31), "someone else's pet is put back");
        assertEquals(PetRetirement.NOT_ENOUGH_CREDITS, retire(30, 11));
        assertTrue(this.inventory.containsKey(30));
        assertEquals(10, this.balance);
    }

    @Test
    void givesTheCreditsBackWhenTheDeleteFails() {
        this.deleteWorks = false;

        assertEquals(PetRetirement.FAILED, retire(30, 4));
        assertTrue(this.inventory.containsKey(30));
        assertEquals(List.of(4), this.refunds);
        assertEquals(10, this.balance);
    }

    @Test
    void priceIsOffUntilEnabledAndNeverNegative() {
        ConfigurationManager config = mock(ConfigurationManager.class);
        when(config.getBoolean(PetRetirement.ENABLED_KEY, false)).thenReturn(false);
        assertEquals(PetRetirement.NOT_OFFERED, PetRetirement.price(config));
        assertEquals(PetRetirement.NOT_OFFERED, PetRetirement.price(null));

        when(config.getBoolean(PetRetirement.ENABLED_KEY, false)).thenReturn(true);
        when(config.getInt(PetRetirement.PRICE_KEY, 0)).thenReturn(-5);
        assertEquals(0, PetRetirement.price(config));
        when(config.getInt(PetRetirement.PRICE_KEY, 0)).thenReturn(25);
        assertEquals(25, PetRetirement.price(config));
    }

    @Test
    void deletesOnlyTheOwnersPetOutsideRooms() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeUpdate()).thenReturn(1, 0);
        Pet pet = pet(30, OWNER);

        assertTrue(PetRetirement.delete(dataSource, pet));
        assertFalse(PetRetirement.delete(dataSource, pet), "no row left");
        assertFalse(PetRetirement.delete(null, pet));
    }
}
