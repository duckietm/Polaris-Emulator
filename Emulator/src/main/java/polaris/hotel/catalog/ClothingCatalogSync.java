package polaris.hotel.catalog;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.database.SqlQueries;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionClothing;

/**
 * Keeps {@code catalog_clothing} in step with the furnidata. Habbo's furnidata gives every clothing furni
 * ({@code specialtype} 23) its figure set ids in {@code customparams} ({@code clothing_toastfriend} -> {@code 6539}),
 * (and the furni's items_base.customparams the same), so a hotel never has to write these rows by hand, and clothing added to the furnidata later is picked up on the
 * next reload. Missing names are added, and a row whose set ids are only zeros (it unlocks nothing) gets the
 * furnidata's ids; any other row a hotel wrote itself is left as it is.
 */
public final class ClothingCatalogSync {
    private static final Logger LOGGER = LoggerFactory.getLogger(ClothingCatalogSync.class);

    /** The furnidata {@code specialtype} of clothing furni. */
    public static final int CLOTHING_SPECIAL_TYPE = 23;

    private static final Pattern SET_IDS = Pattern.compile("\\d+(,\\d+)*");
    /** catalog_clothing.name and .setid are varchar(75). */
    private static final int MAX_LENGTH = 75;

    private ClothingCatalogSync() {}

    /**
     * The figure set ids a furnidata clothing entry unlocks, as catalog_clothing stores them ("3322" or
     * "3359,3360,3361"), or null when its customparams are no set ids or only zeros.
     */
    public static String setIdsOf(String customParams) {
        if (customParams == null) return null;

        String compact = customParams.replaceAll("\\s+", "");

        return !compact.isEmpty()
                        && compact.length() <= MAX_LENGTH
                        && SET_IDS.matcher(compact).matches()
                        && hasNonZeroId(compact)
                ? compact
                : null;
    }

    private static boolean hasNonZeroId(String setIds) {
        for (String id : setIds.split(",")) {
            if (!id.chars().allMatch(c -> c == '0')) return true;
        }

        return false;
    }

    public static Map<String, String> fromItems(Collection<Item> items) {
        Map<String, String> clothing = new LinkedHashMap<>();
        if (items == null) return clothing;

        for (Item item : items) {
            if (item == null
                    || item.getInteractionType() == null
                    || item.getInteractionType().getType() != InteractionClothing.class) continue;

            String setIds = setIdsOf(item.getCustomParams());
            if (setIds != null && item.getName() != null) clothing.putIfAbsent(item.getName(), setIds);
        }

        return clothing;
    }

    /** The furnidata clothing that has no catalog_clothing row yet (names compared case-insensitively). */
    static Map<String, String> missingRows(Map<String, String> furnidataClothing, Collection<String> existingNames) {
        Set<String> existing = new HashSet<>();
        for (String name : existingNames) {
            if (name != null) existing.add(name.trim().toLowerCase(Locale.ROOT));
        }

        Map<String, String> missing = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : furnidataClothing.entrySet()) {
            String name = entry.getKey() == null ? "" : entry.getKey().trim();
            String setIds = setIdsOf(entry.getValue());

            if (name.isEmpty() || name.length() > MAX_LENGTH || setIds == null) continue;
            if (!existing.add(name.toLowerCase(Locale.ROOT))) continue;

            missing.put(name, setIds);
        }

        return missing;
    }

    /**
     * The catalog_clothing rows that unlock nothing (set id "0", empty or no ids) and that the furnidata knows, keyed by
     * the row's own name, with the furnidata's set ids. Rows with real set ids are never in it.
     */
    static Map<String, String> repairableRows(
            Map<String, String> furnidataClothing, Map<String, String> existingSetIdsByName) {
        Map<String, String> furnidata = new HashMap<>();
        for (Map.Entry<String, String> entry : furnidataClothing.entrySet()) {
            String setIds = setIdsOf(entry.getValue());

            if (entry.getKey() != null && setIds != null)
                furnidata.putIfAbsent(entry.getKey().trim().toLowerCase(Locale.ROOT), setIds);
        }

        Map<String, String> repairs = new LinkedHashMap<>();
        for (Map.Entry<String, String> row : existingSetIdsByName.entrySet()) {
            if (row.getKey() == null || setIdsOf(row.getValue()) != null) continue;

            String setIds = furnidata.get(row.getKey().trim().toLowerCase(Locale.ROOT));
            if (setIds != null) repairs.put(row.getKey(), setIds);
        }

        return repairs;
    }

    /**
     * Adds the furnidata clothing that catalog_clothing lacks and gives rows that unlock nothing the furnidata's set
     * ids. Returns how many rows were added or repaired; a database error is logged and changes nothing (the furnidata
     * still loads).
     */
    public static int sync(Map<String, String> furnidataClothing) {
        if (furnidataClothing == null || furnidataClothing.isEmpty()) return 0;

        try {
            Map<String, String> existing = new LinkedHashMap<>();
            SqlQueries.query("SELECT name, setid FROM catalog_clothing", rs -> {
                existing.putIfAbsent(rs.getString(1), rs.getString(2));
                return null;
            });
            List<Map.Entry<String, String>> rows = new ArrayList<>(
                    missingRows(furnidataClothing, existing.keySet()).entrySet());
            List<Map.Entry<String, String>> repairs =
                    new ArrayList<>(repairableRows(furnidataClothing, existing).entrySet());

            if (!rows.isEmpty()) {
                SqlQueries.batchUpdate(
                        "INSERT INTO catalog_clothing (name, setid) VALUES (?, ?)", rows, (statement, row) -> {
                            statement.setString(1, row.getKey());
                            statement.setString(2, row.getValue());
                        });
                LOGGER.info(
                        "Clothing Catalog -> added {} clothing from the furnidata to catalog_clothing", rows.size());
            }

            if (!repairs.isEmpty()) {
                SqlQueries.batchUpdate(
                        "UPDATE catalog_clothing SET setid = ? WHERE name = ?", repairs, (statement, row) -> {
                            statement.setString(1, row.getValue());
                            statement.setString(2, row.getKey());
                        });
                LOGGER.info(
                        "Clothing Catalog -> gave {} catalog_clothing rows without set ids the furnidata's set ids",
                        repairs.size());
            }

            return rows.size() + repairs.size();
        } catch (RuntimeException e) {
            LOGGER.warn("Could not add the furnidata clothing to catalog_clothing", e);
            return 0;
        }
    }
}
