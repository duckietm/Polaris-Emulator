package polaris.messages.incoming.inventory.pets;

import polaris.WiredPlatform;
import polaris.database.Database;
import polaris.hotel.pets.PetRetirement;
import polaris.hotel.users.User;
import polaris.hotel.users.inventory.PetsComponent;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.inventory.RemovePetComposer;
import polaris.messages.outgoing.inventory.pets.PetRetirementResultComposer;

/** Polaris' header 10310: sends an inventory pet to retirement (pet id), answered by 10311. */
public class RetirePetEvent extends MessageHandler {
    private static final String REASON = "pets.retirement";

    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        int petId = this.packet.readInt();
        User user = this.client.getUser();
        if (user == null || user.getInventory() == null) return;

        PetsComponent pets = user.getInventory().getPetsComponent();
        if (pets == null) return;

        Database database = WiredPlatform.database();
        int ownerId = user.getUserInfo().getId();
        int result = PetRetirement.retire(
                ownerId,
                petId,
                PetRetirement.price(WiredPlatform.configuration()),
                pets::takePet,
                pets::addPet,
                credits -> user.tryTakeCredits(credits),
                credits -> user.giveCredits(credits, REASON),
                pet -> {
                    if (!PetRetirement.delete(database == null ? null : database.getDataSource(), pet)) return false;

                    this.client.sendResponse(new RemovePetComposer(pet));
                    return true;
                });

        this.client.sendResponse(new PetRetirementResultComposer(petId, result));
    }
}
