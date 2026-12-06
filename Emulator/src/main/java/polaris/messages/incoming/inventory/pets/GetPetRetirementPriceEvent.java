package polaris.messages.incoming.inventory.pets;

import polaris.WiredPlatform;
import polaris.hotel.pets.PetRetirement;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.inventory.pets.PetRetirementPriceComposer;

/** Polaris' header 10308: what retiring a pet costs, answered by 10309. */
public class GetPetRetirementPriceEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        if (this.client.getUser() == null) return;

        this.client.sendResponse(new PetRetirementPriceComposer(PetRetirement.price(WiredPlatform.configuration())));
    }
}
