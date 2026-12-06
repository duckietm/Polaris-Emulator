package polaris.messages.outgoing.inventory.pets;

import java.util.List;
import polaris.hotel.pets.PetLocations;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/** Polaris' header 10307: the player's pets that stand in rooms, each with its room. */
public class PetLocationsComposer extends MessageComposer {
    private final List<PetLocations.Location> locations;

    public PetLocationsComposer(List<PetLocations.Location> locations) {
        this.locations = locations == null ? List.of() : List.copyOf(locations);
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.PetLocationsComposer);
        this.response.appendInt(this.locations.size());

        for (PetLocations.Location location : this.locations) {
            this.response.appendInt(location.petId());
            this.response.appendString(location.name() == null ? "" : location.name());
            this.response.appendInt(location.type());
            this.response.appendInt(location.race());
            this.response.appendString(location.color() == null ? "" : location.color());
            this.response.appendInt(location.roomId());
            this.response.appendString(location.roomName() == null ? "" : location.roomName());
        }

        return this.response;
    }
}
