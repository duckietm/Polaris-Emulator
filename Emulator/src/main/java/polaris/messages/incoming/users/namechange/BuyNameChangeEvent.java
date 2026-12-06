package polaris.messages.incoming.users.namechange;

import javax.sql.DataSource;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.database.Database;
import polaris.hotel.users.PaidNameChange;
import polaris.hotel.users.User;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.users.UserDataComposer;
import polaris.messages.outgoing.users.namechange.NameChangeBoughtComposer;

/**
 * Polaris' header 10318: buys a name change, answered by 10319. On success the user data says the name may change,
 * and the client opens its name change window.
 */
public class BuyNameChangeEvent extends MessageHandler {
    private static final String REASON = "users.name_change.paid";

    @Override
    public int getRatelimit() {
        return 2000;
    }

    @Override
    public void handle() throws Exception {
        User user = this.client.getUser();
        if (user == null) return;

        ConfigurationManager config = WiredPlatform.configuration();
        Database database = WiredPlatform.database();
        DataSource dataSource = database == null ? null : database.getDataSource();
        int userId = user.getUserInfo().getId();
        int result;

        // One purchase at a time per user: two at once both saw no change allowed yet and both paid.
        synchronized (user.getUserStats()) {
            int price = PaidNameChange.price(config);
            int daysLeft = price < 0
                    ? 0
                    : PaidNameChange.daysLeft(
                            PaidNameChange.lastChange(dataSource, userId),
                            WiredPlatform.unixTimestamp(),
                            PaidNameChange.cooldownDays(config));

            result = PaidNameChange.buy(
                    price,
                    daysLeft,
                    user.getUserStats().allowNameChange,
                    credits -> user.tryTakeCredits(credits),
                    credits -> user.giveCredits(credits, REASON),
                    () -> {
                        if (!PaidNameChange.storeAllowed(dataSource, userId)) return false;

                        user.getUserStats().allowNameChange = true;
                        return true;
                    });
        }

        if (result == PaidNameChange.OK) this.client.sendResponse(new UserDataComposer(user));
        this.client.sendResponse(new NameChangeBoughtComposer(result));
    }
}
