package polaris.messages.outgoing.livecam;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * S→C 10325 (custom): what the livecam shows now. Room id 0 means nothing is on air (no listed room may be shown).
 * The viewer enters the room when the id changes. Layout: int roomId, string roomName, string ownerName,
 * int secondsLeft, int rotateSeconds, int usersInRoom.
 */
public class LivecamStatusComposer extends MessageComposer {
    private final int roomId;
    private final String roomName;
    private final String ownerName;
    private final int secondsLeft;
    private final int rotateSeconds;
    private final int usersInRoom;

    public LivecamStatusComposer(
            int roomId, String roomName, String ownerName, int secondsLeft, int rotateSeconds, int usersInRoom) {
        this.roomId = Math.max(0, roomId);
        this.roomName = roomName == null ? "" : roomName;
        this.ownerName = ownerName == null ? "" : ownerName;
        this.secondsLeft = Math.max(0, secondsLeft);
        this.rotateSeconds = Math.max(0, rotateSeconds);
        this.usersInRoom = Math.max(0, usersInRoom);
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.LivecamStatusComposer);
        this.response.appendInt(this.roomId);
        this.response.appendString(this.roomName);
        this.response.appendString(this.ownerName);
        this.response.appendInt(this.secondsLeft);
        this.response.appendInt(this.rotateSeconds);
        this.response.appendInt(this.usersInRoom);
        return this.response;
    }
}
