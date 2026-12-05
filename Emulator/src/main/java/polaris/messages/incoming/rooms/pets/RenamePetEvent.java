package polaris.messages.incoming.rooms.pets;

import polaris.WiredPlatform;
import polaris.database.Database;
import polaris.hotel.GameEnvironment;
import polaris.hotel.pets.PetRenaming;
import polaris.hotel.users.User;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.incoming.catalog.CheckPetNameEvent;
import polaris.messages.outgoing.rooms.pets.PetRenameResultComposer;

/** Polaris' header 10300: the pet info stand's rename dialog (pet id, new name), answered by 10301. */
public class RenamePetEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        int petId = this.packet.readInt();
        String name = this.packet.readString();
        User user = this.client.getUser();
        if (user == null) return;

        GameEnvironment environment = WiredPlatform.gameEnvironment();
        Database database = WiredPlatform.database();
        int result = PetRenaming.rename(
                user,
                this.currentRoom(),
                petId,
                name,
                CheckPetNameEvent.PET_NAME_LENGTH_MINIMUM,
                CheckPetNameEvent.PET_NAME_LENGTH_MAXIMUM,
                environment == null || environment.getWordFilter() == null
                        ? null
                        : value -> environment.getWordFilter().filter(value, user),
                database == null ? null : database.getDataSource());

        this.client.sendResponse(new PetRenameResultComposer(petId, result));
    }
}
