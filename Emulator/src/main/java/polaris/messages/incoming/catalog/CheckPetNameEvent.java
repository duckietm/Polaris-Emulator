package polaris.messages.incoming.catalog;

import polaris.WiredPlatform;
import polaris.hotel.pets.PetNameRules;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.catalog.PetNameErrorComposer;

public class CheckPetNameEvent extends MessageHandler {
    // The hotel's own limits come from hotel.pets.name.length.min/max (RoomConfigurationBinder, at start and on every
    // configuration update). Reading the configuration here, when the class loads, failed the class for good wherever
    // it loaded first without one, as in a test run, and every later use of it threw NoClassDefFoundError.
    public static volatile int PET_NAME_LENGTH_MINIMUM = 3;
    public static volatile int PET_NAME_LENGTH_MAXIMUM = 15;

    @Override
    public void handle() throws Exception {
        String petName = this.packet.readString();
        this.packet.readInt(); // Name-validation type; this handler validates pet names only.

        int error = PetNameRules.check(petName, this.client.getUser(), WiredPlatform.gameEnvironment());
        this.client.sendResponse(new PetNameErrorComposer(
                error, error == PetNameErrorComposer.NAME_OK ? petName : PetNameRules.detail(error, petName)));
    }
}
