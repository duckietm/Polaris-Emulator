package polaris.hotel.items;

import java.util.Locale;

/**
 * Currency a gift holds instead of (or beside) furni: given to whoever opens the gift. The type is the purse's own:
 * {@link #CREDITS} for credits, 0 for duckets, any other number an activity-point currency.
 */
public record GiftCurrency(int type, int amount) {
    public static final int CREDITS = -1;
    public static final int DUCKETS = 0;

    /** The most one gift may hold, so a typing mistake does not hand out a fortune. */
    public static final int MAX_AMOUNT = 1_000_000;

    private static final String PREFIX = "c:";

    public GiftCurrency {
        if (amount <= 0 || amount > MAX_AMOUNT || type < CREDITS) {
            throw new IllegalArgumentException("invalid gift currency " + type + ":" + amount);
        }
    }

    /** The field of a gift's data that holds its currency, or null when the field is no currency. */
    public static GiftCurrency parse(String field) {
        if (field == null || !field.startsWith(PREFIX)) return null;

        String[] parts = field.substring(PREFIX.length()).split(":");
        if (parts.length != 2) return null;

        try {
            return new GiftCurrency(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * What staff type for a currency gift: {@code credits:500}, {@code duckets:100} or {@code points:5:20} (currency
     * type 5). Null for anything else, a furni id included.
     */
    public static GiftCurrency fromWord(String word) {
        if (word == null) return null;

        String[] parts = word.toLowerCase(Locale.ROOT).split(":");

        try {
            if (parts.length == 2 && parts[0].equals("credits")) {
                return new GiftCurrency(CREDITS, Integer.parseInt(parts[1]));
            }
            if (parts.length == 2 && parts[0].equals("duckets")) {
                return new GiftCurrency(DUCKETS, Integer.parseInt(parts[1]));
            }
            if (parts.length == 3 && parts[0].equals("points")) {
                return new GiftCurrency(Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
            }
        } catch (IllegalArgumentException e) {
            return null;
        }

        return null;
    }

    /** The data of a gift from the hotel that holds only this currency. The message may not contain tabs. */
    public String giftData(String message) {
        return "0\t0\t0\t0\t" + (message == null ? "" : message) + "\t0\t0\t1\t" + PREFIX + this.type + ":"
                + this.amount;
    }

    /** The product code the client names the opened gift by. */
    public String productCode() {
        if (this.type == CREDITS) return "Credits";
        if (this.type == DUCKETS) return "Duckets";

        return "ActivityPoints_" + this.type;
    }

    /** How a command reports it: "500 Credits". */
    public String describe() {
        return this.amount + " " + this.productCode();
    }
}
