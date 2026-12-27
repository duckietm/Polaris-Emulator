package polaris.messages.incoming.rooms.promotions;

import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.catalog.CatalogItem;
import polaris.hotel.catalog.CatalogPage;
import polaris.hotel.catalog.CatalogPageAccessPolicy;
import polaris.hotel.messenger.FriendActivityNotifier;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomRightLevels;
import polaris.hotel.users.User;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.catalog.AlertPurchaseFailedComposer;
import polaris.messages.outgoing.catalog.AlertPurchaseUnavailableComposer;
import polaris.messages.outgoing.catalog.NotEnoughPointsTypeComposer;
import polaris.messages.outgoing.catalog.PurchaseOKComposer;
import polaris.messages.outgoing.navigator.NewNavigatorEventCategoriesComposer;
import polaris.messages.outgoing.rooms.promotions.RoomAdErrorComposer;
import polaris.messages.outgoing.rooms.promotions.RoomPromotionMessageComposer;

public class BuyRoomPromotionEvent extends MessageHandler {
    public static volatile String ROOM_PROMOTION_BADGE = "RADZZ";

    @Override
    public void handle() throws Exception {
        int pageId = this.packet.readInt();
        int itemId = this.packet.readInt();
        int roomId = this.packet.readInt();
        String title = RoomEventText.name(this.packet.readString());
        this.packet.readBoolean(); // extendedPromotion - not used
        String description = RoomEventText.description(this.packet.readString());
        int categoryId = this.packet.readInt();

        if (NewNavigatorEventCategoriesComposer.CATEGORIES.stream().noneMatch(c -> c.getId() == categoryId)) {
            this.refuse();
            return;
        }

        User user = this.client.getUser();
        CatalogPage page = environment().getCatalogManager().getCatalogPage(pageId);

        // The layout alone let anyone buy from a hidden, disabled, staff-only or club-only "roomads" page.
        if (page == null || !page.getLayout().equals("roomads") || !mayUse(page, user)) {
            this.client.sendResponse(new AlertPurchaseUnavailableComposer(AlertPurchaseUnavailableComposer.ILLEGAL));
            return;
        }

        CatalogItem item = page.getCatalogItem(itemId);
        if (item == null) {
            this.refuse();
            return;
        }

        if (!user.getUserInfo().canBuy(item)) {
            this.client.sendResponse(new NotEnoughPointsTypeComposer(
                    user.getUserInfo().getCredits() < item.getCredits(),
                    user.getUserInfo().getCurrencyAmount(item.getPointsType()) < item.getPoints(),
                    item.getPointsType()));
            return;
        }

        Room room = environment().getRoomManager().loadRoom(roomId);

        if (room == null
                || !(room.isOwner(user)
                        || room.hasRights(user)
                        || room.getGuildRightLevel(user).equals(RoomRightLevels.GUILD_ADMIN))) {
            this.refuse();
            return;
        }

        // The event shows in the navigator, in the room and in friends' notifications, hotel-wide.
        String sentTitle = title;
        String sentDescription = description;
        title = environment().getWordFilter().filter(title, user);
        description = environment().getWordFilter().filter(description, user);

        if (!charge(user, item)) {
            this.refuse();
            return;
        }

        // Two buyers at the same moment both saw "not promoted" and both started a new event: the
        // second paid for a promotion that replaced the first instead of extending it.
        boolean newEvent;
        synchronized (room.getPromotionManager()) {
            newEvent = !room.isPromoted();
            if (newEvent) {
                room.createPromotion(title, description, categoryId);
            } else {
                // The paid extension was only kept in memory: the next room load read the old end back.
                room.getPromotion().addEndTimestamp(120 * 60);
                room.getPromotion().needsUpdate = true;
                room.getPromotion().save();
            }
        }

        if (room.isPromoted()) {
            if (newEvent) {
                for (RoomAdErrorComposer notice :
                        RoomEventText.notices(sentTitle, title, sentDescription, description)) {
                    this.client.sendResponse(notice);
                }
            }
            this.client.sendResponse(new PurchaseOKComposer());
            room.sendComposer(new RoomPromotionMessageComposer(room, room.getPromotion()).compose());
            if (newEvent) {
                FriendActivityNotifier.roomEventStarted(
                        user, room.getPromotion().getTitle());
            }

            if (!user.getInventory().getBadgesComponent().hasBadge(BuyRoomPromotionEvent.ROOM_PROMOTION_BADGE)) {
                user.addBadge(BuyRoomPromotionEvent.ROOM_PROMOTION_BADGE);
            }
        } else {
            refund(user, item);
            this.refuse();
        }
    }

    /** Every refused purchase is answered: the shop keeps the event's text and waits for the outcome. */
    private void refuse() {
        this.client.sendResponse(new AlertPurchaseFailedComposer(AlertPurchaseFailedComposer.SERVER_ERROR));
    }

    static boolean mayUse(CatalogPage page, User user) {
        return CatalogPageAccessPolicy.canAccess(
                page, user.getUserInfo().getRank().getId(), user.getUserStats().hasActiveClub());
    }

    /**
     * Takes the price before the event exists. It used to be taken afterwards with giveCredits(-price), which never
     * refuses: a balance spent meanwhile went negative, or the event came for free when the ledger said no.
     */
    static boolean charge(User user, CatalogItem item) {
        boolean credits = item.getCredits() > 0 && !user.hasPermission(Permission.ACC_INFINITE_CREDITS);
        boolean points = item.getPoints() > 0 && !user.hasPermission(Permission.ACC_INFINITE_POINTS);

        if (credits && !user.tryTakeCredits(item.getCredits())) return false;

        if (points && !user.tryTakePoints(item.getPointsType(), item.getPoints())) {
            if (credits) user.giveCredits(item.getCredits());
            return false;
        }

        return true;
    }

    static void refund(User user, CatalogItem item) {
        if (item.getCredits() > 0 && !user.hasPermission(Permission.ACC_INFINITE_CREDITS)) {
            user.giveCredits(item.getCredits());
        }
        if (item.getPoints() > 0 && !user.hasPermission(Permission.ACC_INFINITE_POINTS)) {
            user.givePoints(item.getPointsType(), item.getPoints());
        }
    }

    private static GameEnvironment environment() {
        return Emulator.getGameEnvironment();
    }
}
