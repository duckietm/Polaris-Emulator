package polaris.messages.outgoing.wired;

import polaris.hotel.rooms.variables.PermanentUserVariables;
import polaris.hotel.rooms.variables.RoomWiredVariableCatalog;
import polaris.hotel.rooms.variables.UserVariableHolders;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * Official holder detail list (AIR {@code WiredUserPermanentVariablesList}): the holder, then each permanent variable
 * it holds with its value and its creation and last-update times, as a 64-bit number and as text. A pet
 * (entity type 2) and a bot (4) also carry their owner's id, name and figure; the holder is named by its holder key.
 */
public class WiredUserPermanentVariablesListComposer extends MessageComposer {
    public static final int ENTITY_HABBO = 1;

    private final PermanentUserVariables.Listing listing;

    public WiredUserPermanentVariablesListComposer(PermanentUserVariables.Listing listing) {
        this.listing = listing;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.WiredUserPermanentVariablesListComposer);
        this.response.appendInt(entityType(this.listing.holderKey()));
        this.response.appendInt(this.listing.holderKey());
        this.response.appendString(this.listing.name());
        this.response.appendString(this.listing.figure());
        PermanentUserVariables.Owner owner = this.listing.owner();
        if (owner != null) {
            this.response.appendInt(owner.id());
            this.response.appendString(owner.name());
            this.response.appendString(owner.figure());
        }
        this.response.appendInt(this.listing.entries().size());

        for (PermanentUserVariables.Entry entry : this.listing.entries()) {
            this.response.appendString(entry.variableId());
            this.response.appendInt(entry.value());
            WiredVariableHoldersPageComposer.appendLong(this.response, entry.createdAt());
            this.response.appendString(WiredVariableHoldersPageComposer.formatTimestamp(entry.createdAt()));
            WiredVariableHoldersPageComposer.appendLong(this.response, entry.updatedAt());
            this.response.appendString(WiredVariableHoldersPageComposer.formatTimestamp(entry.updatedAt()));
        }

        return this.response;
    }

    private static int entityType(int holderKey) {
        UserVariableHolders.Kind kind = UserVariableHolders.kindOf(holderKey);
        if (kind == UserVariableHolders.Kind.PET) {
            return RoomWiredVariableCatalog.USER_FILTER_PET;
        }
        return kind == UserVariableHolders.Kind.BOT ? RoomWiredVariableCatalog.USER_FILTER_BOT : ENTITY_HABBO;
    }

    public PermanentUserVariables.Listing getListing() {
        return listing;
    }
}
