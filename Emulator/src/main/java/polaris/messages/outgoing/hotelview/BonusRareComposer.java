package polaris.messages.outgoing.hotelview;

import polaris.Emulator;
import polaris.hotel.users.User;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

public class BonusRareComposer extends MessageComposer {
    private final User user;
    private final BoughtCredits bought;

    public BonusRareComposer(User user) {
        this(user, null);
    }

    /** With {@code bought} the bar shows the bought credits instead of the balance of the points type. */
    public BonusRareComposer(User user, BoughtCredits bought) {
        this.user = user;
        this.bought = bought;
    }

    /** The furni class id of the rare, the credits one costs and how many of them are still to be bought. */
    public record BoughtCredits(int productClassId, int required, int remaining) {}

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.BonusRareComposer);
        this.response.appendString(Emulator.getConfig()
                .getValue(
                        "hotelview.promotional.reward.name",
                        "prizetrophy_breed_gold")); // Furniture Name. Note: Image is in external_variables.txt
        BoughtCredits shown = this.shown();
        this.response.appendInt(shown.productClassId());
        this.response.appendInt(shown.required());
        this.response.appendInt(shown.remaining());

        return this.response;
    }

    private BoughtCredits shown() {
        if (this.bought != null) return this.bought;

        int required = Emulator.getConfig().getInt("hotelview.promotional.points", 120);
        int remaining = Math.max(0, required - this.user.getUserInfo().getBonusRarePoints());

        return new BoughtCredits(
                Emulator.getConfig().getInt("hotelview.promotional.reward.id", 0), required, remaining);
    }

    public User getUser() {
        return user;
    }
}
