package polaris.messages.outgoing.modtool;

import java.util.Arrays;
import polaris.hotel.rooms.Room;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

public class ModToolRoomInfoComposer extends MessageComposer {
    private final Room room;

    public ModToolRoomInfoComposer(Room room) {
        this.room = room;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.ModToolRoomInfoComposer);
        this.response.appendInt(this.room.getId());
        this.response.appendInt(this.room.getCurrentUsers().size());
        this.response.appendBoolean(this.room.getUser(this.room.getOwnerId()) != null);
        this.response.appendInt(this.room.getOwnerId());
        this.response.appendString(this.room.getOwnerName());
        this.response.appendBoolean(true);
        this.response.appendString(this.room.getName());
        this.response.appendString(this.room.getDescription());
        // A room without tags used to send one empty tag (split of "").
        String[] tags = roomTags(this.room.getTags());
        this.response.appendInt(tags.length);
        for (int i = 0; i < tags.length; i++) {
            this.response.appendString(tags[i]);
        }
        return this.response;
    }

    public Room getRoom() {
        return room;
    }

    static String[] roomTags(String tags) {
        if (tags == null || tags.isBlank()) return new String[0];

        return Arrays.stream(tags.split(";"))
                .map(String::trim)
                .filter(tag -> !tag.isEmpty())
                .toArray(String[]::new);
    }
}
