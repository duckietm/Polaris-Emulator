package polaris.hotel.users.clothingvalidation;

import it.unimi.dsi.fastutil.ints.IntCollection;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntPredicate;

/**
 * Sold clothing (a set a clothing furni unlocks: catalog_clothing, filled from the furnidata) may only be worn once the
 * player owns it. Without figuredata this is the one rule the server can still check: the client puts a sold set in
 * the look it saves, and nothing stopped a look with a set the player never bought or redeemed.
 */
public final class SoldClothingCheck {
    /** On by default ({@code hotel.users.clothingvalidation.soldsets}); needs no figuredata. */
    public static final AtomicBoolean ENABLED = new AtomicBoolean(true);

    private SoldClothingCheck() {}

    /** The sets in {@code look} that are sold but not owned, in the order they are worn. */
    public static List<Integer> unownedSoldSets(String look, IntPredicate sold, IntCollection owned) {
        List<Integer> unowned = new ArrayList<>();
        if (look == null || look.isEmpty()) return unowned;

        for (String part : look.split("\\.")) {
            String[] fields = part.split("-");
            if (fields.length < 2) continue;

            int setId;
            try {
                setId = Integer.parseInt(fields[1]);
            } catch (NumberFormatException e) {
                continue;
            }

            if (sold.test(setId) && (owned == null || !owned.contains(setId)) && !unowned.contains(setId)) {
                unowned.add(setId);
            }
        }

        return unowned;
    }
}
