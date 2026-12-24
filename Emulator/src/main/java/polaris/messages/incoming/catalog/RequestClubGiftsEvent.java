package polaris.messages.incoming.catalog;

import polaris.hotel.users.UserStats;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.catalog.ClubGiftsComposer;

/**
 * The club gifts window. Gifts are for members: one whose club ran out keeps the gifts left, but only sees and takes
 * them once a member again, and the wait for the next one stands still until then.
 */
public class RequestClubGiftsEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        UserStats stats = this.client.getUser().getUserStats();
        boolean member = stats.hasActiveClub();

        this.client.sendResponse(new ClubGiftsComposer(
                member ? (int) Math.floor(stats.getTimeTillNextClubGift() / 86400.0) : 0,
                member ? stats.getRemainingClubGifts() : 0,
                (int) Math.floor(stats.getPastTimeAsClub() / 86400.0)));
    }
}
