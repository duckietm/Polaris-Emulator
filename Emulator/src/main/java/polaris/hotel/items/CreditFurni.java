package polaris.hotel.items;

import java.util.Locale;
import java.util.function.ToIntFunction;
import polaris.Emulator;
import polaris.core.ConfigurationManager;

/**
 * The hotel's rule for CFC_ credit furni. Habbo names every CFC_ furni a "Non-redeemable item": it stays furni in
 * the exchange window, the redeem command and a trade. A hotel that wants that sets {@link #SETTING} to 0; without
 * the setting they are redeemed like CF_ furni, as before. Wired chest payments count their value either way.
 */
public final class CreditFurni {
    public static final String SETTING = "hotel.furni.cfc.redeemable";

    /** The activity point type of credits, as a redeemed furni reports it. */
    public static final int CREDITS = -1;

    private CreditFurni() {}

    /** Whether the hotel redeems CFC_ furni; true unless the setting switches it off. */
    public static boolean cfcRedeemable() {
        ConfigurationManager config = Emulator.getConfig();
        return config == null || config.getBoolean(SETTING, true);
    }

    /** Whether a furni of this name is credit furni that can be redeemed: CF_ always, CFC_ where the hotel allows. */
    public static boolean isRedeemableCreditName(String name) {
        return isRedeemableCreditName(name, cfcRedeemable());
    }

    static boolean isRedeemableCreditName(String name, boolean cfcRedeemable) {
        if (name == null) return false;

        return name.startsWith("CF_") || (cfcRedeemable && name.startsWith("CFC_"));
    }

    /** What a furni pays: an activity point type (-1 for credits) and an amount. */
    public record Redeem(int currency, int amount) {}

    /**
     * The currency a furni pays when its name is none of the fixed forms (CF_, CFC_, PF_, DF_): {@code
     * <prefix>_<amount>_<words>}, where a word after the amount names the currency - one with "credit" in it pays
     * credits (BCL_1000_belcredits), one with a name from seasonal.currency.names pays that currency's
     * seasonal.currency.&lt;name&gt; type (XX_50_diamonds, XX_20_duckets, XX_10_shells). Null when no word names a
     * currency, or the amount is not a positive whole number.
     */
    public static Redeem namedCurrency(String name) {
        ConfigurationManager config = Emulator.getConfig();
        if (config == null) return namedCurrency(name, "", currency -> -2);

        return namedCurrency(
                name,
                config.getValue("seasonal.currency.names", ""),
                currency -> config.getInt("seasonal.currency." + currency, -2));
    }

    static Redeem namedCurrency(String name, String configuredNames, ToIntFunction<String> typeOf) {
        if (name == null
                || name.startsWith("CF_")
                || name.startsWith("CFC_")
                || name.startsWith("PF_")
                || name.startsWith("DF_")) return null;

        String[] parts = name.split("_");

        for (int index = 1; index < parts.length; index++) {
            Integer amount = positiveWholeNumber(parts[index]);
            if (amount == null) continue;

            for (int word = index + 1; word < parts.length; word++) {
                Integer currency = currencyOf(parts[word].toLowerCase(Locale.ROOT), configuredNames, typeOf);
                if (currency != null) return new Redeem(currency, amount);
            }

            return null;
        }

        return null;
    }

    /** Credits for a word with "credit" in it, else the configured currency whose name is the longest in the word. */
    private static Integer currencyOf(String word, String configuredNames, ToIntFunction<String> typeOf) {
        if (word.contains("credit")) return CREDITS;
        if (configuredNames == null) return null;

        String found = null;
        for (String configured : configuredNames.split(";")) {
            String currency = configured.strip().toLowerCase(Locale.ROOT);
            if (currency.isEmpty() || !word.contains(currency)) continue;
            if (found == null || currency.length() > found.length()) found = currency;
        }

        if (found == null) return null;

        int type = typeOf.applyAsInt(found);
        return type >= 0 ? type : null;
    }

    private static Integer positiveWholeNumber(String part) {
        if (part.isEmpty() || !part.chars().allMatch(Character::isDigit)) return null;

        try {
            int value = Integer.parseInt(part);
            return value > 0 ? value : null;
        } catch (NumberFormatException tooLarge) {
            return null;
        }
    }
}
