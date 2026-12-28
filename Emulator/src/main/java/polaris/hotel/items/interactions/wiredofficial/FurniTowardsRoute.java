package polaris.hotel.items.interactions.wiredofficial;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;

/**
 * The route of one furni towards a target, for Move Furni Towards. The furni goes onto a target furni it can stand on;
 * otherwise, and always for a user, it stops as soon as its footprint is next to the target.
 *
 * <p>One search runs from the goal back to the furni and settles every tile on a best route, so the steps can then be
 * chosen: straight at the target when that is as short. Height differences make a step dearer, a high climb the most,
 * so a furni walks around a stack when the way around is not much longer.
 */
final class FurniTowardsRoute {
    /** What the room says about the furni's origin on a tile. */
    interface Ground {
        boolean fits(int x, int y);

        /** The height the furni would stand at. */
        double height(int x, int y);
    }

    /** A target: its origin and the tiles it covers from there. */
    record Target(int x, int y, int width, int length, boolean user) {}

    private static final int STEP = 1000;
    private static final int DIAGONAL = 1;
    private static final int LOW_CLIMB = 2;
    private static final int HIGH_CLIMB = 900;
    private static final double LOW_RISE = 0.45;
    private static final double HIGH_RISE_BESIDE = 0.825;
    private static final double HIGH_RISE_ONTO = 1.05;
    /** Asking the room whether the furni fits costs about this many searched tiles. */
    private static final int CHECK_WORK = 12;

    private static final int[] DX = {0, 1, 0, -1, 1, 1, -1, -1};
    private static final int[] DY = {-1, 0, 1, 0, -1, 1, 1, -1};
    private static final int UNSETTLED = -1;

    private final int mapWidth;
    private final int mapLength;
    private final int width;
    private final int length;
    private final Target target;
    private final Ground ground;
    private final byte[] fits;
    private final double[] heights;
    private final int[] settled;
    private final boolean beside;
    private int start;
    private int work;

    FurniTowardsRoute(int mapWidth, int mapLength, int width, int length, Target target, Ground ground) {
        this.mapWidth = mapWidth;
        this.mapLength = mapLength;
        this.width = Math.max(1, width);
        this.length = Math.max(1, length);
        this.target = target;
        this.ground = ground;
        this.fits = new byte[mapWidth * mapLength];
        this.heights = new double[mapWidth * mapLength];
        Arrays.fill(this.heights, Double.NaN);
        this.settled = new int[mapWidth * mapLength];
        Arrays.fill(this.settled, UNSETTLED);
        this.start = UNSETTLED;
        this.beside = target.user() || !this.free(target.x(), target.y());
    }

    /** What working out this route cost, in searched tiles. */
    int work() {
        return this.work;
    }

    /** The tiles from the furni (excluded) on, at most {@code steps} of them; empty when it is there or has no route. */
    List<int[]> walk(int x, int y, int steps) {
        if (!this.inside(x, y) || this.arrived(x, y)) return List.of();
        this.start = this.index(x, y);
        if (!this.search(x, y)) return List.of();
        List<int[]> path = new ArrayList<>();
        int atX = x;
        int atY = y;
        while (path.size() < steps && !this.arrived(atX, atY)) {
            int move = this.bestMove(atX, atY);
            if (move < 0) break;
            atX += DX[move];
            atY += DY[move];
            path.add(new int[] {atX, atY});
        }
        return path;
    }

    private boolean search(int startX, int startY) {
        PriorityQueue<long[]> open = new PriorityQueue<>((a, b) -> Long.compare(a[0], b[0]));
        for (int[] goal : this.goals()) {
            open.add(new long[] {this.estimate(goal[0], goal[1], startX, startY), 0, this.index(goal[0], goal[1])});
        }
        while (!open.isEmpty()) {
            long[] entry = open.poll();
            if (this.settled[this.start] != UNSETTLED && entry[0] > this.settled[this.start]) break;
            int node = (int) entry[2];
            if (this.settled[node] != UNSETTLED) continue;
            this.settled[node] = (int) entry[1];
            this.work++;
            int x = node % this.mapWidth;
            int y = node / this.mapWidth;
            for (int move = 0; move < DX.length; move++) {
                int fromX = x - DX[move];
                int fromY = y - DY[move];
                if (!this.inside(fromX, fromY) || this.settled[this.index(fromX, fromY)] != UNSETTLED) continue;
                if (!this.passable(fromX, fromY) || !this.connected(fromX, fromY, x, y)) continue;
                long cost = entry[1] + this.cost(fromX, fromY, x, y);
                open.add(new long[] {cost + this.estimate(fromX, fromY, startX, startY), cost, this.index(fromX, fromY)
                });
            }
        }
        return this.settled[this.start] != UNSETTLED;
    }

    private int bestMove(int x, int y) {
        int towardX = Integer.signum(this.target.x() - x);
        int towardY = Integer.signum(this.target.y() - y);
        int rest = this.settled[this.index(x, y)];
        int best = -1;
        for (int move = 0; move < DX.length; move++) {
            int nextX = x + DX[move];
            int nextY = y + DY[move];
            if (!this.inside(nextX, nextY) || !this.connected(x, y, nextX, nextY)) continue;
            int next = this.settled[this.index(nextX, nextY)];
            if (next == UNSETTLED || next + this.cost(x, y, nextX, nextY) != rest) continue;
            if (DX[move] == towardX && DY[move] == towardY) return move;
            if (best < 0) best = move;
        }
        return best;
    }

    private List<int[]> goals() {
        if (!this.beside) return List.of(new int[] {this.target.x(), this.target.y()});
        List<int[]> goals = new ArrayList<>();
        for (int x = this.target.x() - this.width; x <= this.target.x() + this.target.width(); x++) {
            for (int y = this.target.y() - this.length; y <= this.target.y() + this.target.length(); y++) {
                if (this.inside(x, y) && this.distance(x, y) == 1 && this.passable(x, y)) goals.add(new int[] {x, y});
            }
        }
        return goals;
    }

    private boolean arrived(int x, int y) {
        int distance = this.distance(x, y);
        return this.beside ? distance <= 1 : distance == 0;
    }

    /** Tiles between the furni's footprint and the target; when it goes onto the target, between their origins. */
    private int distance(int x, int y) {
        if (!this.beside) return Math.max(Math.abs(x - this.target.x()), Math.abs(y - this.target.y()));
        int gapX = Math.max(this.target.x() - (x + this.width - 1), x - (this.target.x() + this.target.width() - 1));
        int gapY = Math.max(this.target.y() - (y + this.length - 1), y - (this.target.y() + this.target.length() - 1));
        return Math.max(0, Math.max(gapX, gapY));
    }

    private int cost(int fromX, int fromY, int toX, int toY) {
        boolean diagonal = fromX != toX && fromY != toY;
        double rise = this.heightOf(toX, toY) - this.heightOf(fromX, fromY);
        int cost = STEP + (diagonal ? DIAGONAL : 0);
        if (rise > LOW_RISE) cost += diagonal ? STEP : LOW_CLIMB;
        if (rise > (this.beside ? HIGH_RISE_BESIDE : HIGH_RISE_ONTO)) {
            cost += Math.max(HIGH_CLIMB, (int) Math.round(rise * 550) - 100);
        }
        return cost;
    }

    private int estimate(int x, int y, int toX, int toY) {
        return STEP * Math.max(Math.abs(x - toX), Math.abs(y - toY));
    }

    /** A diagonal step needs one of the two tiles beside it. */
    private boolean connected(int fromX, int fromY, int toX, int toY) {
        return fromX == toX || fromY == toY || this.passable(fromX, toY) || this.passable(toX, fromY);
    }

    private boolean passable(int x, int y) {
        if (!this.inside(x, y)) return false;
        if (this.index(x, y) == this.start) return true;
        return (!this.beside || this.distance(x, y) > 0) && this.free(x, y);
    }

    private boolean free(int x, int y) {
        if (!this.inside(x, y)) return false;
        int index = this.index(x, y);
        if (this.fits[index] == 0) {
            this.fits[index] = (byte) (this.ground.fits(x, y) ? 1 : 2);
            this.work += CHECK_WORK;
        }
        return this.fits[index] == 1;
    }

    private double heightOf(int x, int y) {
        int index = this.index(x, y);
        if (Double.isNaN(this.heights[index])) this.heights[index] = this.ground.height(x, y);
        return this.heights[index];
    }

    private boolean inside(int x, int y) {
        return x >= 0 && y >= 0 && x < this.mapWidth && y < this.mapLength;
    }

    private int index(int x, int y) {
        return y * this.mapWidth + x;
    }
}
