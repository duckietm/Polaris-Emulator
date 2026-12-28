package polaris.hotel.items.interactions.wiredofficial;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import polaris.hotel.rooms.Room;

/** Where Move Furni Towards takes a furni. */
class FurniTowardsRouteTest {
    private final Set<String> blocked = new HashSet<>();
    private final Map<String, Double> heights = new HashMap<>();

    private FurniTowardsRoute route(int width, int length, FurniTowardsRoute.Target target) {
        return new FurniTowardsRoute(12, 12, width, length, target, new FurniTowardsRoute.Ground() {
            @Override
            public boolean fits(int x, int y) {
                for (int cellX = x; cellX < x + width; cellX++) {
                    for (int cellY = y; cellY < y + length; cellY++) {
                        if (cellX > 11 || cellY > 11 || blocked.contains(cellX + "," + cellY)) return false;
                    }
                }
                return true;
            }

            @Override
            public double height(int x, int y) {
                return heights.getOrDefault(x + "," + y, 0d);
            }
        });
    }

    private static FurniTowardsRoute.Target furni(int x, int y) {
        return new FurniTowardsRoute.Target(x, y, 1, 1, false);
    }

    private static FurniTowardsRoute.Target user(int x, int y) {
        return new FurniTowardsRoute.Target(x, y, 1, 1, true);
    }

    private static String text(List<int[]> path) {
        StringBuilder text = new StringBuilder();
        for (int[] tile : path) text.append(tile[0]).append(',').append(tile[1]).append(' ');
        return text.toString().trim();
    }

    @Test
    void itGoesOntoATargetItCanStandOn() {
        assertEquals("2,1 3,1 4,1", text(this.route(1, 1, furni(4, 1)).walk(1, 1, 100)));
        assertEquals("2,1", text(this.route(1, 1, furni(4, 1)).walk(1, 1, 1)), "no further than its tiles");
        assertEquals("", text(this.route(1, 1, furni(4, 1)).walk(4, 1, 5)), "there already");
    }

    @Test
    void itStopsBesideAUserAndBesideAFurniItCannotStandOn() {
        assertEquals("2,1 3,1", text(this.route(1, 1, user(4, 1)).walk(1, 1, 100)));
        this.blocked.add("4,1");
        assertEquals("2,1 3,1", text(this.route(1, 1, furni(4, 1)).walk(1, 1, 100)));
        assertEquals("", text(this.route(1, 1, user(4, 1)).walk(3, 0, 5)), "a corner touches too");
    }

    @Test
    void aWideFurniStopsWhenItsEdgeTouches() {
        assertEquals("1,1 2,1", text(this.route(2, 2, user(4, 1)).walk(0, 1, 100)));
        assertEquals("", text(this.route(2, 2, user(4, 1)).walk(2, 1, 100)));
    }

    @Test
    void itWalksAroundAWallAndStaysWithoutARoute() {
        for (int y = 0; y < 11; y++) this.blocked.add("3," + y);
        List<int[]> path = this.route(1, 1, furni(5, 9)).walk(1, 9, 100);
        assertEquals("5,9", path.getLast()[0] + "," + path.getLast()[1]);
        assertTrue(path.stream().anyMatch(tile -> tile[0] == 3 && tile[1] == 11));
        this.blocked.add("3,11");
        assertEquals("", text(this.route(1, 1, furni(5, 9)).walk(1, 9, 100)));
    }

    @Test
    void itGoesAroundAHighStack() {
        this.heights.put("3,5", 2.0);
        List<int[]> path = this.route(1, 1, furni(5, 5)).walk(1, 5, 100);
        assertEquals(4, path.size());
        assertFalse(path.stream().anyMatch(tile -> tile[0] == 3 && tile[1] == 5));
    }

    @Test
    void aFurniOnATileItMayNotStandOnStillLeaves() {
        this.blocked.add("1,1");
        assertEquals("2,1 3,1 4,1", text(this.route(1, 1, furni(4, 1)).walk(1, 1, 100)));
    }

    @Test
    void theBudgetFillsUpAndRefills() {
        FurniTowardsBudget budget = FurniTowardsBudget.of(mock(Room.class));
        long now = 5_000L;
        assertFalse(budget.isSpent(now));
        budget.spend(FurniTowardsBudget.CAPACITY);
        assertTrue(budget.isSpent(now + 1));
        assertFalse(budget.isSpent(now + FurniTowardsBudget.WINDOW_NANOS));
        FurniTowardsRoute route = this.route(1, 1, furni(4, 1));
        route.walk(1, 1, 100);
        assertTrue(route.work() > 0);
    }
}
