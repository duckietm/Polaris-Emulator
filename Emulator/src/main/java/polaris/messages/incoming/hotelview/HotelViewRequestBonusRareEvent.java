package polaris.messages.incoming.hotelview;

import polaris.hotel.hotelview.BonusRareCounter;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.hotelview.BonusRareComposer;

public class HotelViewRequestBonusRareEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        if (BonusRareCounter.enabled()) {
            BonusRareCounter.refresh(this.client.getUser(), 0);
            return;
        }

        this.client.sendResponse(new BonusRareComposer(this.client.getUser()));
    }
}
