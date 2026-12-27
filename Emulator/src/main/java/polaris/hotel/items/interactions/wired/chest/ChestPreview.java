package polaris.hotel.items.interactions.wired.chest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Which of its items a chest shows above its lid ({@code wiredchests.settings.appearance.preview.0} to {@code .7}):
 * random, the newest or the oldest ones, each also as "preferably different items", or the ones wired gives away next
 * at random. A random order comes from a hidden number per chest and the item's id, so it stays as it is until the
 * contents change, and then only the items that came or went make a difference.
 */
final class ChestPreview {
    private static final int RANDOM = 1;
    private static final int RANDOM_DIFFERENT = 2;
    private static final int NEWEST = 3;
    private static final int NEWEST_DIFFERENT = 4;
    private static final int OLDEST_DIFFERENT = 6;

    /** The items wired gives away next at random. */
    static final int NEXT_GIVEN = 7;

    private ChestPreview() {}

    private record Type(boolean wallItem, int typeId, String posterId) {
        private static Type of(ChestFurniStoredItem item) {
            return new Type(
                    item.wallItem,
                    item.wireTypeId(),
                    item.wallItem && item.legacyPosterId != null ? item.legacyPosterId : "");
        }
    }

    /** @param oldestFirst the chest's items, oldest first */
    static List<ChestFurniStoredItem> pick(
            List<ChestFurniStoredItem> oldestFirst, int mode, int amount, long previewSeed, long giveSeed) {
        List<ChestFurniStoredItem> picked = new ArrayList<>();
        if (mode <= 0 || amount <= 0) return picked;

        boolean different = mode == RANDOM_DIFFERENT || mode == NEWEST_DIFFERENT || mode == OLDEST_DIFFERENT;
        Set<Integer> taken = new HashSet<>();
        Set<Type> types = new HashSet<>();
        while (picked.size() < amount && taken.size() < oldestFirst.size()) {
            int next = first(oldestFirst, mode, previewSeed, giveSeed, taken, different ? types : Set.of());
            if (next < 0) next = first(oldestFirst, mode, previewSeed, giveSeed, taken, Set.of());
            taken.add(next);
            types.add(Type.of(oldestFirst.get(next)));
            picked.add(oldestFirst.get(next));
        }
        return picked;
    }

    /** The index of the first item in the mode's order that is not taken and of none of the types, or -1. */
    private static int first(
            List<ChestFurniStoredItem> items,
            int mode,
            long previewSeed,
            long giveSeed,
            Set<Integer> taken,
            Set<Type> except) {
        int best = -1;
        long bestRank = 0;
        for (int index = 0; index < items.size(); index++) {
            ChestFurniStoredItem item = items.get(index);
            long rank =
                    switch (mode) {
                        case RANDOM, RANDOM_DIFFERENT -> shuffled(previewSeed, item);
                        case NEWEST, NEWEST_DIFFERENT -> -index;
                        case NEXT_GIVEN -> shuffled(giveSeed, item);
                        default -> index;
                    };
            if (best >= 0 && rank >= bestRank) continue;
            if (taken.contains(index) || (!except.isEmpty() && except.contains(Type.of(item)))) continue;
            best = index;
            bestRank = rank;
        }
        return best;
    }

    /** Puts the items in the random order of {@code seed}. */
    static void sortRandomly(List<ChestFurniStoredItem> items, long seed) {
        items.sort(Comparator.comparingLong(item -> shuffled(seed, item)));
    }

    /** The item's place in the random order of {@code seed} (SplitMix64's finaliser over both). */
    private static long shuffled(long seed, ChestFurniStoredItem item) {
        long mixed = seed + item.inventoryId * 0x9E3779B97F4A7C15L;
        mixed = (mixed ^ (mixed >>> 30)) * 0xBF58476D1CE4E5B9L;
        mixed = (mixed ^ (mixed >>> 27)) * 0x94D049BB133111EBL;
        return mixed ^ (mixed >>> 31);
    }
}
