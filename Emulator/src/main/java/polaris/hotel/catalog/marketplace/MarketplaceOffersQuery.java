package polaris.hotel.catalog.marketplace;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import polaris.util.SqlLikeEscaper;

/**
 * The public marketplace listing: one row per furni, or per limited-edition serial unless the
 * serials are combined, represented by its cheapest active listing and carrying the count, the
 * average and the price range of every active listing of that furni.
 *
 * <p>The listings are aggregated in one pass that also names the cheapest one, the catalog link
 * and the sales of the day are each computed once and joined, and the requested order is
 * applied to the final rows before the result cap. Furni the catalog no longer sells are listed too,
 * and every poster number is a furni of its own.
 * Prices stay without the sale commission: the offers composer adds it.
 */
final class MarketplaceOffersQuery {

    static final int RESULT_LIMIT = 250;

    /** Listings older than this are expired and no longer offered. */
    static final int LISTING_WINDOW_SECONDS = 172800;

    /** The search's average price is that of the sales of this many days, as AIR labels it. */
    static final int AVERAGE_DAYS = 7;

    private MarketplaceOffersQuery() {}

    /** Every poster is one base furni; the number in its data says which poster it is. Empty for any other furni. */
    static String posterOf(String base, String item) {
        return "(CASE WHEN " + base + ".item_name = 'poster' THEN " + item + ".extra_data ELSE '' END)";
    }

    /** AIR's "Type" menu of the search (offer source): every offer, collectibles only, furni only. */
    static final int SOURCE_ALL = 0;

    static final int SOURCE_COLLECTIBLES = 1;
    static final int SOURCE_FURNI = 2;

    /**
     * One search. A price bound is applied when it is positive (the upper one only above the
     * lower one) and compared with the price the buyer pays: commission included for furni, the
     * asking price for a collectible. Collectible offers are only listed while
     * {@code includeCollectibles} is on (the Collectibles marketplace is enabled).
     */
    record Request(
            int minPrice,
            int maxPrice,
            String search,
            int sort,
            boolean combineUniques,
            int offerSource,
            boolean includeCollectibles,
            int collectibleWindowSeconds) {

        /** A furni-only search, as before the Collectibles marketplace. */
        Request(int minPrice, int maxPrice, String search, int sort, boolean combineUniques) {
            this(minPrice, maxPrice, search, sort, combineUniques, SOURCE_FURNI, false, LISTING_WINDOW_SECONDS);
        }

        boolean listsFurni() {
            return this.offerSource != SOURCE_COLLECTIBLES;
        }

        boolean listsCollectibles() {
            return this.includeCollectibles && this.offerSource != SOURCE_FURNI;
        }

        boolean hasMinPrice() {
            return this.minPrice > 0;
        }

        boolean hasMaxPrice() {
            return this.maxPrice > 0 && this.maxPrice > this.minPrice;
        }

        boolean hasSearch() {
            return this.search != null && !this.search.isEmpty();
        }
    }

    static String sql(Request request) {
        StringBuilder sql = new StringBuilder(1600);

        sql.append("SELECT m.id, m.item_id, m.user_id, m.price, m.timestamp, m.sold_timestamp, m.state,")
                .append(" m.nft, g.base_item_id, mi.limited_data AS ltd_data, g.poster,")
                .append(" COALESCE(s.sold_avg, 0) AS avg, g.minPrice, g.maxPrice, g.number,")
                .append(" COALESCE(s.sold_today, 0) AS sold_count_today\n");

        sql.append("FROM (\n")
                .append("    SELECT li.item_id AS base_item_id, l.nft AS nft, ")
                .append(posterOf("lb", "li"))
                .append(" AS poster, MIN(l.price) AS minPrice,")
                .append(" MAX(l.price) AS maxPrice, COUNT(*) AS number,\n")
                .append("        CAST(SUBSTRING_INDEX(GROUP_CONCAT(l.id ORDER BY l.price ASC, l.id ASC SEPARATOR ','),")
                .append(" ',', 1) AS UNSIGNED) AS cheapest_id\n")
                .append("    FROM marketplace_items l\n")
                .append("    INNER JOIN items li ON li.id = l.item_id\n")
                .append("    INNER JOIN items_base lb ON lb.id = li.item_id\n")
                // A private offer is for its recipient alone and never listed.
                .append("    WHERE l.state = 1 AND l.recipient_id = 0")
                .append(" AND ((l.nft = 0 AND l.timestamp > ?) OR (l.nft = 1 AND l.timestamp > ?))")
                .append(" AND l.price BETWEEN ? AND ?\n");
        if (!request.listsFurni() && !request.listsCollectibles()) {
            sql.append("        AND 0 = 1\n");
        } else if (!request.listsFurni()) {
            sql.append("        AND l.nft = 1\n");
        } else if (!request.listsCollectibles()) {
            sql.append("        AND l.nft = 0\n");
        }
        if (request.hasMinPrice()) {
            sql.append("        AND ").append(BUYER_PRICE).append(" >= ?\n");
        }
        if (request.hasMaxPrice()) {
            sql.append("        AND ").append(BUYER_PRICE).append(" <= ?\n");
        }
        // A collectible offer and an older credit offer of the same nft_* furni stay separate rows.
        sql.append(
                        request.combineUniques()
                                ? "    GROUP BY li.item_id, l.nft, poster\n"
                                : "    GROUP BY li.item_id, l.nft, poster, li.limited_data\n")
                .append(") g\n")
                .append("INNER JOIN items_base bi ON bi.id = g.base_item_id\n");

        if (request.hasSearch()) {
            sql.append("LEFT JOIN (\n")
                    .append("    SELECT (ci.item_ids + 0) AS base_item_id, MAX(ci.catalog_name LIKE ?) AS name_match\n")
                    .append("    FROM catalog_items ci\n")
                    .append("    GROUP BY (ci.item_ids + 0)\n")
                    .append(") cat ON cat.base_item_id = g.base_item_id\n");
        }

        // The cheapest listing represents the furni.
        sql.append("INNER JOIN marketplace_items m ON m.id = g.cheapest_id\n")
                .append("INNER JOIN items mi ON mi.id = m.item_id\n");

        sql.append("LEFT JOIN (\n")
                .append("    SELECT si.item_id AS base_item_id, sl.nft AS nft, ")
                .append(posterOf("sb", "si"))
                .append(" AS poster, FLOOR(AVG(sl.price)) AS sold_avg,\n")
                .append("        SUM(sl.sold_timestamp >= UNIX_TIMESTAMP(CURDATE())) AS sold_today\n")
                .append("    FROM marketplace_items sl\n")
                .append("    INNER JOIN items si ON si.id = sl.item_id\n")
                .append("    INNER JOIN items_base sb ON sb.id = si.item_id\n")
                .append("    WHERE sl.state = 2 AND sl.recipient_id = 0")
                .append(" AND sl.sold_timestamp >= UNIX_TIMESTAMP(CURDATE() - INTERVAL ")
                .append(AVERAGE_DAYS)
                .append(" DAY)")
                .append(" AND sl.sold_timestamp < UNIX_TIMESTAMP(CURDATE() + INTERVAL 1 DAY)\n")
                .append("    GROUP BY si.item_id, sl.nft, poster\n")
                .append(") s ON s.base_item_id = g.base_item_id AND s.nft = g.nft AND s.poster = g.poster\n");

        if (request.hasSearch()) {
            sql.append("WHERE (bi.public_name LIKE ? OR cat.name_match = 1)\n");
        }

        return sql.append("ORDER BY ")
                .append(orderBy(request.sort()))
                .append(", g.base_item_id ASC, m.id ASC\n")
                .append("LIMIT ")
                .append(RESULT_LIMIT)
                .toString();
    }

    /**
     * Binds the values in statement order: the listing windows of furni and of collectibles, the listing price bounds, the
     * requested band, then the escaped search once for the catalog names and once for the furni
     * name. Returns the next free parameter index.
     */
    static int bind(PreparedStatement statement, Request request, int nowUnix, int minListingPrice, int maxListingPrice)
            throws SQLException {
        int index = 1;
        statement.setInt(index++, nowUnix - LISTING_WINDOW_SECONDS);
        statement.setInt(index++, nowUnix - request.collectibleWindowSeconds());
        statement.setInt(index++, minListingPrice);
        statement.setInt(index++, maxListingPrice);
        if (request.hasMinPrice()) {
            statement.setInt(index++, request.minPrice());
        }
        if (request.hasMaxPrice()) {
            statement.setInt(index++, request.maxPrice());
        }
        if (request.hasSearch()) {
            String pattern = "%" + SqlLikeEscaper.escape(request.search()) + "%";
            statement.setString(index++, pattern);
            statement.setString(index++, pattern);
        }
        return index;
    }

    /** The price the buyer pays: commission on top for furni, the asking price for a collectible. */
    private static final String BUYER_PRICE =
            "(CASE WHEN l.nft = 1 THEN l.price ELSE CEIL(l.price + (l.price / 100)) END)";

    private static String orderBy(int sort) {
        return switch (sort) {
            case 6 -> "g.number ASC";
            case 5 -> "g.number DESC";
            case 4 -> "sold_count_today ASC";
            case 3 -> "sold_count_today DESC";
            case 2 -> "g.minPrice ASC";
            default -> "g.minPrice DESC";
        };
    }
}
