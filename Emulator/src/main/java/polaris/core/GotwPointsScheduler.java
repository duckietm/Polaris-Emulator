package polaris.core;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.users.User;

/**
 * Timed "game of the week" points: every {@code hotel.auto.gotwpoints.interval} seconds each online user gets their
 * rank's GOTW amount in one currency. This is a hotel extra, not something official Habbo has, so it is off unless
 * {@code hotel.auto.gotwpoints.enabled} is 1.
 *
 * <p>The currency is the type behind {@code seasonal.currency.<hotel.auto.gotwpoints.name>}, or else
 * {@code hotel.auto.gotwpoints.type}.
 */
public class GotwPointsScheduler extends Scheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GotwPointsScheduler.class);

    public static boolean IGNORE_HOTEL_VIEW;
    public static boolean IGNORE_IDLED;
    public static String GOTW_POINTS_NAME;
    public static double HC_MODIFIER;

    private volatile boolean warnedMissingCurrency;

    public GotwPointsScheduler() {
        super(Emulator.getConfig().getInt("hotel.auto.gotwpoints.interval"));
        this.reloadConfig();
    }

    public void reloadConfig() {
        if (Emulator.getConfig().getBoolean("hotel.auto.gotwpoints.enabled")) {
            IGNORE_HOTEL_VIEW = Emulator.getConfig().getBoolean("hotel.auto.gotwpoints.ignore.hotelview");
            IGNORE_IDLED = Emulator.getConfig().getBoolean("hotel.auto.gotwpoints.ignore.idled");
            HC_MODIFIER = Emulator.getConfig().getDouble("hotel.auto.gotwpoints.hc_modifier", 1.0);
            GOTW_POINTS_NAME = Emulator.getConfig().getValue("hotel.auto.gotwpoints.name");

            this.restart();
        } else {
            this.setDisposed(true);
        }
    }

    @Override
    protected void tick() {
        ConfigurationManager config = Emulator.getConfig();
        int type = currencyType(config, GOTW_POINTS_NAME);
        if (type == -1) {
            // A name with no seasonal.currency.<name> behind it, and no type of its own, used to pay into currency
            // type -1, which is no currency at all. Say so once instead.
            this.warnMissingCurrencyOnce();
            return;
        }

        for (User user :
                Emulator.getGameEnvironment().getUserManager().getOnlineUsers().values()) {
            try {
                if (user == null) continue;

                if (user.getUserInfo().getCurrentRoom() == null && IGNORE_HOTEL_VIEW) continue;

                if (IGNORE_IDLED
                        && user.getRoomUnit() != null
                        && user.getRoomUnit().isIdle()) continue;

                int amount = (int) (user.getUserInfo().getRank().getGotwTimerAmount()
                        * (user.getUserStats().hasActiveClub() ? HC_MODIFIER : 1.0));

                // A rank that earns nothing is skipped: it used to get a payout of 0 every interval.
                if (amount <= 0) continue;

                user.givePoints(type, amount);
            } catch (Exception e) {
                LOGGER.error("Caught exception", e);
            }
        }
    }

    /**
     * The currency type to pay: the seasonal currency of that name, or else {@code hotel.auto.gotwpoints.type} (a
     * setting every hotel has, which was never read). -1 when neither is set.
     */
    static int currencyType(ConfigurationManager config, String name) {
        int type = name == null || name.isBlank() ? -1 : config.getInt("seasonal.currency." + name, -1);

        return type != -1 ? type : config.getInt("hotel.auto.gotwpoints.type", -1);
    }

    private void warnMissingCurrencyOnce() {
        if (this.warnedMissingCurrency) {
            return;
        }

        this.warnedMissingCurrency = true;
        LOGGER.warn(
                "Game of the week points are enabled for '{}', but seasonal.currency.{} is not configured: "
                        + "nothing is paid until it is set.",
                GOTW_POINTS_NAME,
                GOTW_POINTS_NAME);
    }
}
