package polaris.hotel.navigation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What a text typed in the navigator's search field finds. A prefix picks one thing to look at ({@code owner:},
 * {@code roomname:}, {@code tag:}, {@code group:}, and ours: {@code desc:}, {@code promo:}); without one the text is
 * looked for in the owner, the room name and the tags.
 *
 * <ul>
 *   <li>an owner is the whole user name, not a part of it;
 *   <li>a room name or a group name matches where a word starts with the text ("lab" finds "Wired lab", not
 *       "Collaboration");
 *   <li>a tag is the whole tag, wherever it stands in the room's tags;
 *   <li>a description and a promotion match anywhere in their text.
 * </ul>
 *
 * The rooms of an owner with that name come first in a search without a prefix, then the busiest rooms. Everything the
 * player typed is a bound parameter; in a pattern it only ever stands for itself.
 */
public final class NavigatorTextSearch {
    /** The rooms a "show more" search lists at most. */
    public static final int EXPANDED_LIMIT = 100;

    private static final String OWNER =
            "rooms.owner_id = (SELECT users.id FROM users WHERE users.username = ? LIMIT 1)";
    private static final String ROOM_NAME = "rooms.name REGEXP ?";
    private static final String TAG = "CONCAT(';', rooms.tags, ';') LIKE ?";
    private static final String GROUP =
            "EXISTS (SELECT 1 FROM guilds WHERE guilds.id = rooms.guild_id AND guilds.name REGEXP ?)";
    private static final String DESCRIPTION = "rooms.description LIKE ?";
    private static final String PROMOTION =
            "EXISTS (SELECT 1 FROM room_promotions WHERE room_promotions.room_id = rooms.id"
                    + " AND room_promotions.end_timestamp >= UNIX_TIMESTAMP()"
                    + " AND CONCAT(room_promotions.title, ' ', room_promotions.description) LIKE ?)";

    private NavigatorTextSearch() {}

    /** What the text is looked for in. */
    public enum Field {
        ANYTHING(""),
        ROOM_NAME("roomname:"),
        OWNER("owner:"),
        TAG("tag:"),
        GROUP("group:"),
        DESCRIPTION("desc:"),
        PROMOTION("promo:");

        private final String prefix;

        Field(String prefix) {
            this.prefix = prefix;
        }
    }

    /** A search text split into what it looks at and the text to find. */
    public record Query(Field field, String text) {
        /** Nothing to look for: such a search finds no rooms and does not reach the database. */
        public boolean isBlank() {
            return this.text.isEmpty();
        }
    }

    /** A room search ready to run: its SQL and the values of its placeholders, in order. */
    public record Statement(String sql, List<Object> parameters) {}

    /** What a search looks at in one room. No group or no running promotion is an empty text. */
    public record RoomText(
            String owner, String name, String tags, String group, String description, String promotion) {}

    /**
     * Whether a room is found by a query, by the rules of {@link #statement}: for a tab that searches its own rooms
     * (my world, favourites, official rooms, room ads) instead of every room in the database.
     */
    public static boolean matches(Query query, RoomText room) {
        String text = query.text();

        if (text.isEmpty()) return false;

        return switch (query.field()) {
            case OWNER -> isOwner(query, room);
            case ROOM_NAME -> startsAWord(room.name(), text);
            case TAG -> hasTag(room.tags(), text);
            case GROUP -> startsAWord(room.group(), text);
            case DESCRIPTION -> containsText(room.description(), text);
            case PROMOTION -> containsText(room.promotion(), text);
            case ANYTHING -> isOwner(query, room) || startsAWord(room.name(), text) || hasTag(room.tags(), text);
        };
    }

    /** Whether the room's owner is who the query names: such rooms come first in a search without a prefix. */
    public static boolean isOwner(Query query, RoomText room) {
        return (query.field() == Field.ANYTHING || query.field() == Field.OWNER)
                && room.owner() != null
                && room.owner().equalsIgnoreCase(query.text());
    }

    private static boolean startsAWord(String value, String text) {
        if (value == null) return false;

        String haystack = value.toLowerCase(Locale.ROOT);
        String needle = text.toLowerCase(Locale.ROOT);

        for (int at = haystack.indexOf(needle); at >= 0; at = haystack.indexOf(needle, at + 1)) {
            if (at == 0 || !isAsciiLetterOrDigit(haystack.charAt(at - 1))) return true;
        }

        return false;
    }

    private static boolean hasTag(String tags, String text) {
        if (tags == null) return false;

        for (String tag : tags.split(";", -1)) {
            if (tag.equalsIgnoreCase(text)) return true;
        }

        return false;
    }

    private static boolean containsText(String value, String text) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(text.toLowerCase(Locale.ROOT));
    }

    private static boolean isAsciiLetterOrDigit(int character) {
        return (character >= '0' && character <= '9')
                || (character >= 'a' && character <= 'z')
                || (character >= 'A' && character <= 'Z');
    }

    /** Splits a search text at a known prefix; a text with another prefix, or none, is looked for as it is. */
    public static Query parse(String raw) {
        String text = raw == null ? "" : raw.trim();
        String lower = text.toLowerCase(Locale.ROOT);

        for (Field field : Field.values()) {
            if (!field.prefix.isEmpty() && lower.startsWith(field.prefix)) {
                return new Query(field, text.substring(field.prefix.length()).trim());
            }
        }

        return new Query(Field.ANYTHING, text);
    }

    /**
     * The search for a query: the matching rooms, busiest first, at most {@code limit}.
     *
     * @param showInvisible staff who may enter any room also find invisible rooms
     * @param category a room category to stay in, or a negative number for every category
     */
    public static Statement statement(Query query, boolean showInvisible, int category, int limit) {
        List<Object> parameters = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT rooms.* FROM rooms WHERE (");

        sql.append(condition(query, parameters)).append(')');

        if (!showInvisible) {
            sql.append(" AND rooms.state <> 'invisible'");
        }

        if (category >= 0) {
            sql.append(" AND rooms.category = ?");
            parameters.add(category);
        }

        sql.append(" ORDER BY ");

        if (query.field() == Field.ANYTHING) {
            sql.append('(').append(OWNER).append(") DESC, ");
            parameters.add(query.text());
        }

        sql.append("rooms.users DESC, rooms.id ASC LIMIT ?");
        parameters.add(Math.max(1, limit));

        return new Statement(sql.toString(), List.copyOf(parameters));
    }

    private static String condition(Query query, List<Object> parameters) {
        String text = query.text();

        switch (query.field()) {
            case OWNER -> {
                parameters.add(text);
                return OWNER;
            }
            case ROOM_NAME -> {
                parameters.add(wordStart(text));
                return ROOM_NAME;
            }
            case TAG -> {
                parameters.add(wholeTag(text));
                return TAG;
            }
            case GROUP -> {
                parameters.add(wordStart(text));
                return GROUP;
            }
            case DESCRIPTION -> {
                parameters.add(anywhere(text));
                return DESCRIPTION;
            }
            case PROMOTION -> {
                parameters.add(anywhere(text));
                return PROMOTION;
            }
            default -> {
                parameters.add(text);
                parameters.add(wordStart(text));
                parameters.add(wholeTag(text));
                return OWNER + " OR " + ROOM_NAME + " OR " + TAG;
            }
        }
    }

    /**
     * A pattern that finds the text where a word starts, in any letter case (room names are stored case sensitive).
     * Every ASCII character that is not a letter or a digit is escaped, so "(" or "." is only itself.
     */
    static String wordStart(String text) {
        StringBuilder pattern = new StringBuilder("(?i)(^|[^[:alnum:]])");

        text.codePoints().forEach(character -> {
            if (character <= 127 && !isAsciiLetterOrDigit(character)) pattern.append('\\');
            pattern.appendCodePoint(character);
        });

        return pattern.toString();
    }

    /** A LIKE pattern for the text as one whole tag in a ";"-separated, ";"-wrapped tag list. */
    static String wholeTag(String text) {
        return "%;" + escapeLike(text) + ";%";
    }

    /** A LIKE pattern for the text anywhere. */
    static String anywhere(String text) {
        return "%" + escapeLike(text) + "%";
    }

    private static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
