package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.messenger.FriendActivityNotifier;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomPromotion;
import polaris.hotel.users.User;
import polaris.hotel.users.UserManager;
import polaris.messages.incoming.rooms.items.RoomItemInputGuard;
import polaris.messages.incoming.rooms.promotions.BuyRoomPromotionEvent;
import polaris.messages.outgoing.navigator.NewNavigatorEventCategoriesComposer;
import polaris.messages.outgoing.rooms.promotions.RoomPromotionMessageComposer;

/**
 * Gives a user a room ad (room event) for a room they own or have rights in, online or offline (a CMS game reward), as
 * if they bought it: two hours per ad, shown in the navigator. A room that already runs one gets the extra time; its
 * title stays. An online user also gets the room ad badge and their friends hear of a new event.
 */
public class GiveRoomAd extends RCONMessage<GiveRoomAd.GiveRoomAdJSON> {
    /** One ad runs as long as one bought in the shop. */
    static final int AD_SECONDS = 120 * 60;

    /** At most one day of ads at once. */
    static final int MAXIMUM_AMOUNT = 12;

    public GiveRoomAd() {
        super(GiveRoomAdJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveRoomAdJSON json) {
        String validationError = check(json);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        if (NewNavigatorEventCategoriesComposer.CATEGORIES.stream().noneMatch(c -> c.getId() == json.category_id)) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "invalid category";
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        User user = environment.getUserManager().getUser(json.user_id);
        if (user == null && UserManager.getOfflineUserInfo(json.user_id) == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        Room room = environment.getRoomManager().loadRoom(json.room_id, true);
        if (room == null) {
            this.status = RCONMessage.ROOM_NOT_FOUND;
            this.message = "room not found";
            return;
        }

        if (room.getOwnerId() != json.user_id && !room.getRights().contains(json.user_id)) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "user has no rights in the room";
            return;
        }

        // The event shows in the navigator, in the room and in friends' notifications, hotel-wide.
        String title = environment.getWordFilter().filter(json.title.strip(), user);
        String description =
                environment.getWordFilter().filter(json.description == null ? "" : json.description.strip(), user);

        boolean newEvent = !room.isPromoted();
        int extraSeconds = AD_SECONDS * (newEvent ? json.amount - 1 : json.amount);
        if (newEvent) {
            room.createPromotion(title, description, json.category_id);
        }

        RoomPromotion promotion = room.getPromotion();
        if (promotion != null && extraSeconds > 0) {
            promotion.addEndTimestamp(extraSeconds);
            promotion.needsUpdate = true;
            promotion.save();
        }

        if (!room.isPromoted()) {
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give room ad";
            return;
        }

        room.sendComposer(new RoomPromotionMessageComposer(room, room.getPromotion()).compose());

        if (user != null) {
            if (newEvent)
                FriendActivityNotifier.roomEventStarted(
                        user, room.getPromotion().getTitle());
            if (!user.getInventory().getBadgesComponent().hasBadge(BuyRoomPromotionEvent.ROOM_PROMOTION_BADGE)) {
                user.addBadge(BuyRoomPromotionEvent.ROOM_PROMOTION_BADGE);
            }
        }

        this.message = user != null ? "" : "offline";
    }

    /** Why the payload is refused, or null when it may be given (the category is checked against the hotel later). */
    static String check(GiveRoomAdJSON json) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }

        if (json.room_id <= 0) {
            return "invalid room";
        }

        if (json.title == null
                || json.title.isBlank()
                || json.title.strip().length() > RoomItemInputGuard.MAX_PROMOTION_TITLE_LENGTH) {
            return "invalid title";
        }

        if (json.description != null
                && json.description.strip().length() > RoomItemInputGuard.MAX_PROMOTION_DESCRIPTION_LENGTH) {
            return "invalid description";
        }

        return RconGrantGuard.validatePositiveAmount(json.amount, MAXIMUM_AMOUNT, "amount");
    }

    static class GiveRoomAdJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        @Positive(message = "invalid room")
        public int room_id = -1;

        /** Up to 64 characters; word-filtered. Kept when the room already runs an ad. */
        @Size(max = 256, message = "invalid title")
        public String title;

        /** Up to 64 characters; word-filtered. */
        @Size(max = 256, message = "invalid description")
        public String description = "";

        /** A navigator event category id. */
        public int category_id = 1;

        /** How many ads of two hours (1 - 12, default 1). */
        public int amount = 1;
    }
}
