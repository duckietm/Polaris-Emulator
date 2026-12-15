package polaris.messages.incoming.rooms.pets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.Item;
import polaris.hotel.users.UserItem;

/** Horse items are claimed before the horse changes, rented products are not used, and pet boxes respect the room. */
class PetItemClaimOrderTest {
    private static final Path PETS = Path.of("src/main/java/polaris/messages/incoming/rooms/pets");

    private static UserItem furni(String name) {
        Item base = mock(Item.class);
        when(base.getName()).thenReturn(name);
        UserItem item = mock(UserItem.class);
        when(item.getBaseItem()).thenReturn(base);
        return item;
    }

    @Test
    void horseItemsAreRecognisedWithoutChangingTheHorse() {
        assertTrue(PetUseItemEvent.isHorseItem(furni("horse_saddle1")));
        assertTrue(PetUseItemEvent.isHorseItem(furni("horse_dye_3")));
        assertTrue(PetUseItemEvent.isHorseItem(furni("horse_hairstyle_2")));
        assertFalse(PetUseItemEvent.isHorseItem(furni("horse_dye_x")));
        assertFalse(PetUseItemEvent.isHorseItem(furni("mnstr_fert")));
    }

    @Test
    void theItemIsClaimedBeforeTheHorseChanges() throws Exception {
        String event = Files.readString(PETS.resolve("PetUseItemEvent.java"));
        int horse = event.indexOf("private void useOnHorse(");
        int claim = event.indexOf("if (!this.claim(room, item)) return;", horse);
        int apply = event.indexOf("applyHorseItem(item, horse);", horse);

        assertTrue(horse > 0 && claim > horse && apply > claim);
    }

    @Test
    void rentedProductsAndBoxesAreNotUsed() throws Exception {
        assertTrue(Files.readString(PETS.resolve("PetUseItemEvent.java"))
                .contains("item == null || item.hasRentPeriod()"));
        assertTrue(Files.readString(PETS.resolve("PetPackageNameEvent.java")).contains("!item.hasRentPeriod()"));
    }

    @Test
    void aPetBoxIsNotOpenedWherePetsAreNotAllowed() throws Exception {
        String box = Files.readString(PETS.resolve("PetPackageNameEvent.java"));

        int guard = box.indexOf("PetPlaceEvent.mayHavePets(room, this.client.getUser())");
        int claim = box.indexOf("room.claimItem(item)");
        assertTrue(guard > 0 && claim > guard);
    }
}
