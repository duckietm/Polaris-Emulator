package polaris.messages.incoming.inventory.pets;

import polaris.WiredPlatform;
import polaris.database.Database;
import polaris.hotel.pets.PetLocations;
import polaris.hotel.users.User;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.inventory.pets.PetLocationsComposer;

/** Polaris' header 10306: where the player's placed pets stand, answered by 10307. */
public class GetPetLocationsEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        User user = this.client.getUser();
        if (user == null) return;

        Database database = WiredPlatform.database();
        this.client.sendResponse(new PetLocationsComposer(PetLocations.load(
                database == null ? null : database.getDataSource(),
                user.getUserInfo().getId())));
    }
}
