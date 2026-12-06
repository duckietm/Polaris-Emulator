package polaris.messages.outgoing.inventory.pets;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/** Polaris' header 10309: what retiring a pet costs in credits, -1 while the hotel does not offer it. */
public class PetRetirementPriceComposer extends MessageComposer {
    private final int credits;

    public PetRetirementPriceComposer(int credits) {
        this.credits = credits;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.PetRetirementPriceComposer);
        this.response.appendInt(this.credits);
        return this.response;
    }
}
