package polaris.threading.runnables;

import polaris.Emulator;
import polaris.hotel.guides.GuideTour;
import polaris.hotel.users.User;

/** Passes the tour on when the guide it was offered to did not answer in time. */
public class GuideFindNewHelper implements Runnable {
    private final GuideTour tour;
    private final User helper;
    private final int checkSum;

    public GuideFindNewHelper(GuideTour tour, User helper) {
        this.tour = tour;
        this.helper = helper;
        this.checkSum = tour.checkSum;
    }

    @Override
    public void run() {
        Emulator.getGameEnvironment().getGuideManager().expireOffer(this.tour, this.helper, this.checkSum);
    }
}
