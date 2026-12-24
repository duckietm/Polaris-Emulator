package polaris.messages.outgoing.inventory;

import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.InventoryCategory;
import polaris.hotel.items.InventoryFlags;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.users.UserItem;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

public class InventoryUpdateItemComposer extends MessageComposer {
    private final UserItem userItem;

    public InventoryUpdateItemComposer(UserItem item) {
        this.userItem = item;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.InventoryItemUpdateComposer);
        this.response.appendInt(BuildersClubItemIds.toWire(this.userItem.getGiftAdjustedId()));
        this.response.appendString(this.userItem.getBaseItem().getType().code);
        this.response.appendInt(BuildersClubItemIds.toWire(this.userItem.getId()));
        this.response.appendInt(this.userItem.getBaseItem().getSpriteId());

        this.response.appendInt(InventoryCategory.of(this.userItem));
        InventoryCategory.appendStuffData(this.response, this.userItem);
        this.response.appendBoolean(InventoryFlags.recyclable(this.userItem.getBaseItem()));
        this.response.appendBoolean(this.userItem.getBaseItem().allowTrade());
        this.response.appendBoolean(
                !this.userItem.isLimited() && this.userItem.getBaseItem().allowInventoryStack());
        this.response.appendBoolean(InventoryFlags.sellable(this.userItem.getBaseItem()));
        this.response.appendInt(this.userItem.getSecondsToExpiration());
        this.response.appendBoolean(this.userItem.hasRentPeriod());
        this.response.appendInt(-1);

        if (this.userItem.getBaseItem().getType() == FurnitureType.FLOOR) {
            this.response.appendString(""); // slotId
            this.response.appendInt(InventoryCategory.extraOf(this.userItem));
        }
        this.response.appendInt(100);
        return this.response;
    }

    public UserItem getUserItem() {
        return userItem;
    }
}
