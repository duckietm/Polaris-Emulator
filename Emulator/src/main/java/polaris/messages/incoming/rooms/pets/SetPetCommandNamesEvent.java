package polaris.messages.incoming.rooms.pets;

import polaris.hotel.pets.PetCommandNames;
import polaris.hotel.users.User;
import polaris.messages.incoming.MessageHandler;

/**
 * Polaris' header 10324: the player's client says on entering a room what it calls the pet commands, one
 * {@code id=name} per line. It only changes which words this player's own commands are recognised by.
 */
public class SetPetCommandNamesEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        String names = this.packet.readString();

        User user = this.client.getUser();
        if (user == null) return;

        user.setPetCommandNames(PetCommandNames.parse(names));
    }
}
