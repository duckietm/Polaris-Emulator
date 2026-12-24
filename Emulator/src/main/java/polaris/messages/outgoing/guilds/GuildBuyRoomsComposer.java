package polaris.messages.outgoing.guilds;

import java.util.Collection;
import java.util.Set;
import polaris.Emulator;
import polaris.hotel.rooms.Room;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

public class GuildBuyRoomsComposer extends MessageComposer {
    private final Collection<Room> rooms;
    private final Set<Integer> roomsWithRights;

    public GuildBuyRoomsComposer(Collection<Room> rooms) {
        this(rooms, Set.of());
    }

    /** {@code roomsWithRights}: the rooms where someone was given rights, which the creator warns about. */
    public GuildBuyRoomsComposer(Collection<Room> rooms, Set<Integer> roomsWithRights) {
        this.rooms = rooms;
        this.roomsWithRights = roomsWithRights;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.GuildBuyRoomsComposer);
        this.response.appendInt(Emulator.getConfig().getInt("catalog.guild.price"));
        this.response.appendInt(this.rooms.size());

        for (Room room : this.rooms) {
            this.response.appendInt(room.getId());
            this.response.appendString(room.getName());
            this.response.appendBoolean(this.roomsWithRights.contains(room.getId()));
        }

        this.response.appendInt(5);

        this.response.appendInt(10);
        this.response.appendInt(3);
        this.response.appendInt(4);

        this.response.appendInt(25);
        this.response.appendInt(17);
        this.response.appendInt(5);

        this.response.appendInt(25);
        this.response.appendInt(17);
        this.response.appendInt(3);

        this.response.appendInt(29);
        this.response.appendInt(11);
        this.response.appendInt(4);

        this.response.appendInt(0);
        this.response.appendInt(0);
        this.response.appendInt(0);
        return this.response;
    }

    public Collection<Room> getRooms() {
        return rooms;
    }
}
