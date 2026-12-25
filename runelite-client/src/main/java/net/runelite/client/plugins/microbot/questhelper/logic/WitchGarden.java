package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.ArrayList;
import java.util.List;
import net.runelite.api.coords.WorldPoint;

/**
 * Plans the walk round the garden in Witch's House. The witch paces up and down between two hedges and throws out
 * anyone she sees. Where she can see through the gaps depends on where she is, so time the whole walk around hers.
 */
final class WitchGarden {
    /** The tiles the witch walks on. */
    static final int WEST = 2903, EAST = 2931, SOUTH = 3462, NORTH = 3464;
    private static final int HORIZON = 220;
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

    /** More when she is close, and nothing when she can't see the tile from there or a tile further on. */
    private int danger(int tile, int witchX, int witchY) {
        int cost = 0;
        for (int x = Math.max(WEST, witchX - 1); x <= Math.min(EAST, witchX + 1); x++) {
            if (seen[tile][x - WEST][witchY - SOUTH]) {
                cost = Math.max(cost, SEEN_COST + 200 * (EAST - WEST - Math.min(EAST - WEST, Math.abs(ROUTE.get(tile).getX() - x))));
            }
        }
        return cost;
    }

    /**
     * Where to click now, as a place on the route, or {@code from} to stay put. Looks for the walk on which she sees
     * the player least, and the quickest one of those.
     *
     * @param heading 1 when the witch walks east, -1 when she walks west
     * @param speed   tiles a tick: 2 when running
     */
    int next(int from, int goal, WorldPoint witch, int heading, int speed) {
        if (from == goal || witch == null) {
            return goal;
        }
        int size = ROUTE.size();
        int witchY = Math.max(SOUTH, Math.min(NORTH, witch.getY()));
        int witchX = Math.max(WEST, Math.min(EAST, witch.getX()));
        int[][] cost = new int[HORIZON + 1][size];
        for (int i = 0; i < size; i++) {
            cost[HORIZON][i] = i == goal ? 0 : SEEN_COST * 20 + Math.abs(goal - i);
        }
        for (int tick = HORIZON - 1; tick >= 0; tick--) {
            int x = predict(witchX, heading, tick + 1);
            int[] danger = new int[size];
            for (int i = 0; i < size; i++) {
                danger[i] = danger(i, x, witchY);
            }
            for (int i = 0; i < size; i++) {
                int best = Integer.MAX_VALUE;
                for (int move = -speed; move <= speed; move++) {
                    int to = i + move;
                    if (to >= 0 && to < size) {
                        // A click can take effect a tick late, so being left behind has to be safe as well.
                        best = Math.min(best, cost[tick + 1][to] + Math.max(danger[to], danger[i]));
                    }
                }
                cost[tick][i] = i == goal ? 0 : best + 1;
            }
        }
        // Follow the plan until it waits or turns back: one click covers that much.
        int at = from, direction = 0;
        for (int tick = 0; tick < HORIZON && at != goal; tick++) {
            int x = predict(witchX, heading, tick + 1);
            int best = Integer.MAX_VALUE, to = at;
            for (int move : speed == 2 ? new int[]{0, 2, -2, 1, -1} : new int[]{0, 1, -1}) {
                int tile = at + move;
                if (tile >= 0 && tile < size) {
                    int c = cost[tick + 1][tile] + Math.max(danger(tile, x, witchY), danger(at, x, witchY));
                    if (c < best) {
                        best = c;
                        to = tile;
                    }
                }
            }
            int step = Integer.signum(to - at);
            if (step == 0 || direction != 0 && step != direction) {
                break;
            }
            direction = step;
            boolean shorter = Math.abs(to - at) < speed;
            at = to;
            if (shorter) {
                break; // a run covers two tiles a tick, so only the last step can be a single one
            }
        }
        return at;
    }
}
