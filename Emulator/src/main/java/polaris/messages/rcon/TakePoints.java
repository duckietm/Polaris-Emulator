package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;

/**
 * RCON {@code takepoints} {@code {user_id, points, type}}: removes an activity-point currency (duckets, diamonds,
 * seasonal points, ...) from a user, online or offline, atomically through the economy ledger, and refuses with
 * status {@link RCONMessage#INSUFFICIENT_FUNDS} ({@code "insufficient funds"}) when the balance does not cover the
 * amount. The counterpart of {@code givepoints}; see {@link RconCurrencyTake} for every answer.
 */
public class TakePoints extends RCONMessage<TakePoints.JSONTakePoints> {
    private final RconCurrencyTake.Wallets wallets;

    public TakePoints() {
        this(new RconCurrencyTake.Live());
    }

    TakePoints(RconCurrencyTake.Wallets wallets) {
        super(JSONTakePoints.class);
        this.wallets = wallets;
    }

    @Override
    public void handle(Gson gson, JSONTakePoints object) {
        RconCurrencyTake.Outcome outcome = RconCurrencyTake.take(
                this.wallets, RconCurrencyTake.POINTS, object.user_id, object.type, object.points);
        this.status = outcome.status();
        this.message = outcome.message();
    }

    static class JSONTakePoints {

        @Positive(message = "invalid user")
        public int user_id;

        @Positive(message = "invalid points")
        public int points;

        @Min(value = 0, message = "invalid currency type")
        public int type;
    }
}
