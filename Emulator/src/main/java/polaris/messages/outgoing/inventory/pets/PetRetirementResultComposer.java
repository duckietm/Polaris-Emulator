package polaris.messages.outgoing.inventory.pets;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/** Polaris' header 10311: the answer to a retirement, the pet and a result code of {@code PetRetirement}. */
public class PetRetirementResultComposer extends MessageComposer {
    private final int petId;
    private final int result;

    public PetRetirementResultComposer(int petId, int result) {
        this.petId = petId;
        this.result = result;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.PetRetirementResultComposer);
        this.response.appendInt(this.petId);
        this.response.appendInt(this.result);
        return this.response;
    }
}
