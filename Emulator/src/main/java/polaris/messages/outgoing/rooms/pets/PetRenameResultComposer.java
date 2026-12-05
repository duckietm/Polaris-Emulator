package polaris.messages.outgoing.rooms.pets;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/** Polaris' header 10301: pet id and the result of a rename ({@code PetRenaming.OK} = 0, else why not). */
public class PetRenameResultComposer extends MessageComposer {
    private final int petId;
    private final int result;

    public PetRenameResultComposer(int petId, int result) {
        this.petId = petId;
        this.result = result;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.PetRenameResultComposer);
        this.response.appendInt(this.petId);
        this.response.appendInt(this.result);
        return this.response;
    }
}
