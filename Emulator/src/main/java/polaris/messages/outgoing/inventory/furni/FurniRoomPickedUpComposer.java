package polaris.messages.outgoing.inventory.furni;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/** Polaris' header 10315: the answer to taking the player's furni back from a room (room, result, count). */
public class FurniRoomPickedUpComposer extends MessageComposer {
    private final int roomId;
    private final int result;
    private final int count;

    public FurniRoomPickedUpComposer(int roomId, int result, int count) {
        this.roomId = roomId;
        this.result = result;
        this.count = count;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.FurniRoomPickedUpComposer);
        this.response.appendInt(this.roomId);
        this.response.appendInt(this.result);
        this.response.appendInt(this.count);
        return this.response;
    }
}
