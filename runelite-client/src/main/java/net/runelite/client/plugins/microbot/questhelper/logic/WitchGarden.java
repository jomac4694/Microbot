package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.coords.WorldPoint;

/**
 * Plans the walk round the garden in Witch's House. The witch paces up and down between two hedges and throws out
 * anyone she sees. Where she can see through the gaps depends on where she is, so time the whole walk around hers.
 */
final class WitchGarden {
    /** The witch walks from one end to the other along y = 3463, one tile a tick, and turns without a pause. */
    static final int WEST = 2904, EAST = 2930, SOUTH = 3462, NORTH = 3464;
    /** Further than this a click can land somewhere else. */
    private static final int LONGEST_CLICK = 10;
    private static final int SEEN_COST = 10_000;

    private static final int[][] TURNS = {
            {2901, 3465}, {2901, 3460}, {2933, 3460}, {2933, 3466}, {2912, 3466}, {2912, 3467}, {2911, 3467}, {2911, 3469}
    };
    /** From just behind the house to the fountain. The shed's door is beside the tile {@link #SHED_DOOR}. */
    static final List<WorldPoint> ROUTE = route();
    static final int HOUSE_DOOR = 0;
    static final int SHED_DOOR = ROUTE.indexOf(new WorldPoint(2933, 3463, 0));
    static final int FOUNTAIN = ROUTE.size() - 1;

    /** seen[i][x][y]: can the witch see the i-th tile of the route from this tile of hers? */
    private final boolean[][][] seen;

    WitchGarden(boolean[][][] seen) {
        this.seen = seen;
    }

    private static List<WorldPoint> route() {
        List<WorldPoint> tiles = new ArrayList<>();
        int x = TURNS[0][0], y = TURNS[0][1];
        tiles.add(new WorldPoint(x, y, 0));
        for (int[] turn : TURNS) {
            while (x != turn[0] || y != turn[1]) {
                x += Integer.signum(turn[0] - x);
                y += Integer.signum(turn[1] - y);
                tiles.add(new WorldPoint(x, y, 0));
            }
        }
        return tiles;
    }

    /** The place on the route nearest to this tile, or -1 when it is not on or right beside the route. */
    static int indexOf(WorldPoint at) {
        int best = -1, distance = 2;
        for (int i = 0; i < ROUTE.size(); i++) {
            int d = ROUTE.get(i).distanceTo(at);
            if (d < distance) {
                best = i;
                distance = d;
            }
        }
        return best;
    }

    /** Where she will be, when she walks one tile a tick and turns round at the ends. */
    static int predict(int x, int heading, int ticks) {
        for (int i = 0; i < ticks; i++) {
            if (x + heading < WEST || x + heading > EAST) {
                heading = -heading;
            }
            x += heading;
        }
        return x;
    }

    /** The next tile to click on the way to a stop: never past the end of the run. */
    static int clickTowards(int from, int stop) {
        return from + Integer.signum(stop - from) * Math.min(LONGEST_CLICK, Math.abs(stop - from));
    }

    /** For the log and the test: per tile of the route, the places on her walk she sees it from, as hex bits. */
    String describe() {
        StringBuilder s = new StringBuilder();
        for (boolean[][] tile : seen) {
            int bits = 0;
            for (int x = 0; x < tile.length; x++) {
                bits |= tile[x][3463 - SOUTH] ? 1 << x : 0;
            }
            s.append(Integer.toHexString(bits)).append(' ');
        }
        return s.toString().trim();
    }

    /** Her whole round, there and back. */
    static final int ROUND = 2 * (EAST - WEST);

    /** Where she is that many ticks after setting off from the west end. */
    static int place(int tick) {
        int t = Math.floorMod(tick, ROUND);
        return t <= EAST - WEST ? WEST + t : EAST - (t - (EAST - WEST));
    }

    private static int tickOf(int x, int heading) {
        return heading > 0 ? x - WEST : ROUND - (x - WEST);
    }

    /** What it costs to be on a tile at that moment: a lot when she sees it, and more when she is close. */
    private int danger(int tile, int witchY, int tick) {
        int x = place(tick);
        return seen[tile][x - WEST][witchY - SOUTH]
                ? SEEN_COST + 200 * (EAST - WEST - Math.min(EAST - WEST, Math.abs(ROUTE.get(tile).getX() - x))) : 0;
    }

    /** A dash that starts at that moment or a tick later: a click doesn't always take effect at once. */
    private int dash(int from, int to, int tick, int speed, int witchY) {
        int length = Math.abs(to - from), direction = Integer.signum(to - from), ticks = (length + speed - 1) / speed;
        int cost = ticks + 1 + danger(from, witchY, tick + 1);
        for (int i = 1; i <= ticks; i++) {
            int tile = from + direction * Math.min(length, i * speed);
            cost += Math.max(danger(tile, witchY, tick + i), danger(tile, witchY, tick + i + 1));
        }
        return cost;
    }

    /** plan[tick of her round][tile] = the best tile to dash to, or the tile itself to wait. Kept per goal. */
    private final Map<String, int[][]> plans = new HashMap<>();

    private int[][] plan(int goal, int speed, int witchY) {
        int size = ROUTE.size();
        int[][][] dash = new int[ROUND][size][size];
        for (int t = 0; t < ROUND; t++) {
            for (int from = 0; from < size; from++) {
                for (int to = 0; to < size; to++) {
                    dash[t][from][to] = from == to ? 1 + danger(from, witchY, t + 1) : dash(from, to, t, speed, witchY);
                }
            }
        }
        int[][] cost = new int[ROUND][size], plan = new int[ROUND][size];
        for (int[] row : cost) {
            Arrays.fill(row, SEEN_COST * 1000);
        }
        for (boolean better = true; better; ) {
            better = false;
            for (int t = ROUND - 1; t >= 0; t--) {
                cost[t][goal] = 0;
                plan[t][goal] = goal;
                for (int from = 0; from < size; from++) {
                    for (int to = 0; to < size && from != goal; to++) {
                        int ticks = from == to ? 1 : (Math.abs(to - from) + speed - 1) / speed + 1;
                        int c = dash[t][from][to] + cost[(t + ticks) % ROUND][to];
                        if (c < cost[t][from]) {
                            cost[t][from] = c;
                            plan[t][from] = to;
                            better = true;
                        }
                    }
                }
            }
        }
        return plan;
    }

    /**
     * Where to dash to now, as a place on the route, or {@code from} to stay put: the way on which she sees the
     * player least, and the quickest one of those.
     *
     * @param heading 1 when the witch walks east, -1 when she walks west
     * @param speed   tiles a tick: 2 when running
     */
    int next(int from, int goal, WorldPoint witch, int heading, int speed) {
        if (from == goal || witch == null) {
            return goal;
        }
        int y = Math.max(SOUTH, Math.min(NORTH, witch.getY()));
        int x = Math.max(WEST, Math.min(EAST, witch.getX()));
        return plans.computeIfAbsent(goal + ":" + speed + ":" + y, k -> plan(goal, speed, y))
                [Math.floorMod(tickOf(x, heading), ROUND)][from];
    }
}
