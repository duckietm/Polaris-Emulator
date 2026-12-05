package polaris.messages.incoming.users.namechange;

import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.database.Database;
import polaris.hotel.users.PaidNameChange;
import polaris.hotel.users.User;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.users.namechange.NameChangeOfferComposer;

/** Polaris' header 10316: what a name change costs and when one can be bought, answered by 10317. */
public class GetNameChangeOfferEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        User user = this.client.getUser();
        if (user == null) return;

        ConfigurationManager config = WiredPlatform.configuration();
        int price = PaidNameChange.price(config);
        int daysLeft = 0;

        if (price >= 0) {
            Database database = WiredPlatform.database();
            daysLeft = PaidNameChange.daysLeft(
                    PaidNameChange.lastChange(
                            database == null ? null : database.getDataSource(),
                            user.getUserInfo().getId()),
                    WiredPlatform.unixTimestamp(),
                    PaidNameChange.cooldownDays(config));
        }

        this.client.sendResponse(new NameChangeOfferComposer(price, daysLeft, user.getUserStats().allowNameChange));
    }
}
