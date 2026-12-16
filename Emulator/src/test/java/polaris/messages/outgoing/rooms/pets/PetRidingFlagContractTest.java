package polaris.messages.outgoing.rooms.pets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The client reads "is ridden" where the server sent "anyone can ride", and hid the saddle of a free horse. */
class PetRidingFlagContractTest {

    private static final Path MAIN = Path.of("src/main/java/polaris/messages/outgoing/rooms/pets");

    @Test
    void theFigureUpdateSendsWhetherTheHorseIsRidden() throws Exception {
        String figure = Files.readString(MAIN.resolve("RoomPetHorseFigureComposer.java"));

        assertTrue(figure.contains("this.response.appendBoolean(this.pet.getRider() != null);"));
        assertFalse(figure.contains("appendBoolean(this.pet.anyoneCanRide())"));
    }

    @Test
    void theRoomListSendsTheDirectionAndWhetherThePetIsRidden() throws Exception {
        String pets = Files.readString(MAIN.resolve("RoomPetComposer.java"));

        assertTrue(pets.contains("pet.getRoomUnit().getBodyRotation().getValue()"));
        assertTrue(pets.contains("pet instanceof RideablePet rideable && rideable.getRider() != null"));
    }
}
