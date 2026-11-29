package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import polaris.hotel.economy.EconomyLedger;

/**
 * RCON {@code takecredits} {@code {user_id, credits}}: removes credits from a user, online or offline, atomically
 * through the economy ledger, and refuses with status {@link RCONMessage#INSUFFICIENT_FUNDS} ({@code "insufficient
 * funds"}) when the balance does not cover the amount. The counterpart of {@code givecredits}; see
 * {@link RconCurrencyTake} for every answer.
 */
public class TakeCredits extends RCONMessage<TakeCredits.JSONTakeCredits> {
    private final RconCurrencyTake.Wallets wallets;

    public TakeCredits() {
        this(new RconCurrencyTake.Live());
    }

    TakeCredits(RconCurrencyTake.Wallets wallets) {
        super(JSONTakeCredits.class);
        this.wallets = wallets;
    }

    @Override
    public void handle(Gson gson, JSONTakeCredits object) {
        RconCurrencyTake.Outcome outcome = RconCurrencyTake.take(
                this.wallets, RconCurrencyTake.CREDITS, object.user_id, EconomyLedger.CREDITS, object.credits);
        this.status = outcome.status();
        this.message = outcome.message();
    }

    static class JSONTakeCredits {

        @Positive(message = "invalid user")
        public int user_id;

        @Positive(message = "invalid credits")
        public int credits;
    }
}
