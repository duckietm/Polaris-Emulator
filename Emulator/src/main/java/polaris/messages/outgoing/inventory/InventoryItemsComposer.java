package polaris.messages.outgoing.inventory;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.InventoryCategory;
import polaris.hotel.items.InventoryFlags;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.users.UserItem;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

public class InventoryItemsComposer extends MessageComposer {
    private static final Logger LOGGER = LoggerFactory.getLogger(InventoryItemsComposer.class);

    private final int fragmentNumber;
    private final int totalFragments;
    private final Int2ObjectMap<UserItem> items;

    public InventoryItemsComposer(int fragmentNumber, int totalFragments, Int2ObjectMap<UserItem> items) {
        this.fragmentNumber = fragmentNumber;
        this.totalFragments = totalFragments;
        this.items = items;
    }

    @Override
    protected ServerMessage composeInternal() {
        try {
            this.response.init(Outgoing.InventoryItemsComposer);
            this.response.appendInt(this.totalFragments);
            this.response.appendInt(this.fragmentNumber - 1);
            this.response.appendInt(this.items.size());

            for (UserItem userItem : this.items.values()) {
                this.serializeItem(userItem);
            }
            return this.response;
        } catch (Exception e) {
            LOGGER.error("Caught exception", e);
        }

        return null;
    }

    private void serializeItem(UserItem userItem) {
        this.response.appendInt(BuildersClubItemIds.toWire(userItem.getGiftAdjustedId()));
        this.response.appendString(userItem.getBaseItem().getType().code);
        this.response.appendInt(BuildersClubItemIds.toWire(userItem.getId()));
        this.response.appendInt(userItem.getBaseItem().getSpriteId());

        this.response.appendInt(InventoryCategory.of(userItem));
        InventoryCategory.appendStuffData(this.response, userItem);
        this.response.appendBoolean(InventoryFlags.recyclable(userItem.getBaseItem()));
        this.response.appendBoolean(userItem.getBaseItem().allowTrade());
        this.response.appendBoolean(
                !userItem.isLimited() && userItem.getBaseItem().allowInventoryStack());
        this.response.appendBoolean(InventoryFlags.sellable(userItem.getBaseItem()));
        this.response.appendInt(userItem.getSecondsToExpiration());
        this.response.appendBoolean(true);
        this.response.appendInt(-1);

        if (userItem.getBaseItem().getType() == FurnitureType.FLOOR) {
            this.response.appendString("");
            this.response.appendInt(InventoryCategory.extraOf(userItem));
        }
    }

    public void addExtraDataToResponse(UserItem userItem) {
        this.response.appendInt(0);
        this.response.appendString(userItem.getExtradata());
    }

    public int getFragmentNumber() {
        return fragmentNumber;
    }

    public int getTotalFragments() {
        return totalFragments;
    }

    public Int2ObjectMap<UserItem> getItems() {
        return items;
    }
}
