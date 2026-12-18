package polaris.messages.outgoing.wiredofficial;

import java.util.List;
import polaris.hotel.wiredofficial.WiredCinematicOperation;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * Wired cinematic camera operations (AIR 848): {@code int roomId, int count}, then per operation {@code int code, int
 * paramCount, int[paramCount] params} and, only for a speech (80), {@code string text}. The client applies them in
 * order while it is in that room. Sent only to the viewers a box selected.
 */
public class CinematicOperationsComposer extends MessageComposer {
    private final int roomId;
    private final List<WiredCinematicOperation> operations;

    public CinematicOperationsComposer(int roomId, List<WiredCinematicOperation> operations) {
        this.roomId = roomId;
        this.operations = operations == null ? List.of() : List.copyOf(operations);
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.CinematicOperationsComposer);
        this.response.appendInt(this.roomId);
        this.response.appendInt(this.operations.size());
        for (WiredCinematicOperation operation : this.operations) {
            int[] params = operation.params();
            this.response.appendInt(operation.code());
            this.response.appendInt(params.length);
            for (int param : params) this.response.appendInt(param);
            if (operation.code() == WiredCinematicOperation.SPEECH) this.response.appendString(operation.text());
        }
        return this.response;
    }
}
