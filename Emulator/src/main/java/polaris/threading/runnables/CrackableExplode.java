package polaris.threading.runnables;

import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.items.CrackableReward;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemManager;
import polaris.hotel.items.interactions.InteractionCrackable;
import polaris.hotel.items.interactions.InteractionTrophy;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.users.subscriptions.SubscriptionClub;
import polaris.messages.outgoing.inventory.AddUserItemComposer;
import polaris.messages.outgoing.inventory.InventoryRefreshComposer;
import polaris.messages.outgoing.rooms.items.AddFloorItemComposer;
import polaris.messages.outgoing.rooms.items.RemoveFloorItemComposer;

public class CrackableExplode implements Runnable {
    private static final Logger LOGGER = LoggerFactory.getLogger(CrackableExplode.class);

    private final Room room;
    private final InteractionCrackable userItem;
    private final User user;
    private final boolean toInventory;
    private final short x;
    private final short y;
    /** The text a mystery trophy's owner typed, engraved in the trophy that comes out; null for any other crackable. */
    private final String inscription;

    public CrackableExplode(Room room, InteractionCrackable item, User user, boolean toInventory, short x, short y) {
        this(room, item, user, toInventory, x, y, null);
    }

    public CrackableExplode(
            Room room,
            InteractionCrackable item,
            User user,
            boolean toInventory,
            short x,
            short y,
            String inscription) {
        this.room = room;
        this.userItem = item;
        this.user = user;
        this.toInventory = toInventory;
        this.inscription = inscription;

        this.x = x;
        this.y = y;
    }

    @Override
    public void run() {
        if (this.userItem.getRoomId() == 0) {
            return;
        }

        // A temporary copy (the "place furni" wired) has no database row and no owner:
        // breaking one must not mint the reward furni. Second line of defence - saving
        // a crackable as that box's template is refused too.
        if (this.userItem.isTemporary()) {
            return;
        }

        ItemManager itemManager = gameEnvironment().getItemManager();
        Item rewardItem =
                itemManager.getCrackableReward(this.userItem.getBaseItem().getId());
        boolean deleteCrackable = !this.userItem.resetable();

        // The crackable's row goes and the reward's row comes in one transaction: before, the box was
        // deleted first and a failed reward insert lost it, or a failed delete let it be cracked again.
        UserItem newItem;
        try {
            newItem = itemManager.crackInTransaction(
                    this.userItem,
                    deleteCrackable,
                    this.userItem.allowAnyone() ? this.user.getUserInfo().getId() : this.userItem.getUserId(),
                    rewardItem,
                    this.rewardExtradata(rewardItem));
        } catch (SQLException e) {
            LOGGER.error("Crackable {} could not be paid out, it stays as it was", this.userItem.getId(), e);
            return;
        }

        giveSubscription(
                this.user,
                itemManager.getCrackableData(this.userItem.getBaseItem().getId()));

        if (deleteCrackable) {
            this.room.removeUserItem(this.userItem);
            this.room.sendComposer(new RemoveFloorItemComposer(this.userItem, true).compose());
            this.userItem.setRoomId(0);
        } else {
            this.userItem.reset(this.room);
        }

        if (newItem != null) {
            // Add to inventory in case if isn't possible place the item or in case is wall item
            if (this.toInventory || newItem.getBaseItem().getType() == FurnitureType.WALL) {
                this.user.getInventory().getItemsComponent().addItem(newItem);
                this.user.getClient().sendResponse(new AddUserItemComposer(newItem));
                this.user.getClient().sendResponse(new InventoryRefreshComposer());
            } else {
                newItem.setX(this.x);
                newItem.setY(this.y);
                newItem.setZ(this.room.getStackHeight(this.x, this.y, false));
                newItem.setRoomId(this.room.getId());
                newItem.needsUpdate(true);
                this.room.addUserItem(newItem);
                this.room.updateItem(newItem);
                this.room.sendComposer(new AddFloorItemComposer(
                                newItem, this.room.getFurniOwnerNames().get(newItem.getUserId()))
                        .compose());
            }
        }

        this.room.updateTile(this.room.getLayout().getTile(this.x, this.y));
    }

    private String rewardExtradata(Item reward) {
        if (this.inscription == null
                || reward == null
                || reward.getInteractionType().getType() != InteractionTrophy.class) return "";

        return gameEnvironment().getCatalogManager().prepareFurnitureExtraData(this.user, reward, this.inscription);
    }

    private static GameEnvironment gameEnvironment() {
        return Emulator.getGameEnvironment();
    }

    /** The subscription a subscription box gives, once the box is used up. */
    static void giveSubscription(User user, CrackableReward rewardData) {
        if (user == null
                || user.getUserStats() == null
                || rewardData == null
                || rewardData.subscriptionType == null
                || rewardData.subscriptionDuration <= 0) {
            return;
        }

        switch (rewardData.subscriptionType) {
            case CLUB:
                user.getUserStats().createSubscription(SubscriptionClub.CLUB, rewardData.subscriptionDuration * 86400);
                break;
            case BUILDERS_CLUB:
                user.getUserStats().createSubscription("BUILDERS_CLUB", rewardData.subscriptionDuration * 86400);
                break;
        }
    }
}
