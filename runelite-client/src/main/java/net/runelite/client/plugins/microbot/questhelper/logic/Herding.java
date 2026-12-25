package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.IntStream;
import net.runelite.api.coords.WorldPoint;

/**
 * Where to stand to push an animal somewhere. A prod sends it four tiles straight away from the player,
 * or until something is in the way.
 */
class Herding {
    interface Ground {
        boolean canStep(int x, int y, int dx, int dy);
    }

    static final int UNKNOWN = 500; // about what losing the animal costs
    static final int PUSH = 4;
    private static final int TURN = 8; // getting round to another side takes about as long as the animal walks this far
    private static final int LONGEST_RUN = 40;
    static final int NEAR = 2; // this close to the goal is there
    private static final int[][] WAYS = {{0, 1}, {0, -1}, {1, 0}, {-1, 0}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    /** The player always steps to a straight side of the animal first, so a diagonal push doesn't exist. */
    private static final int PUSH_WAYS = 4;

    private final Ground ground;
    private final WorldPoint goal;
    private final Map<WorldPoint, Integer> toGoal;
    private final Map<WorldPoint, Double> cost;

    Herding(Ground ground, WorldPoint goal, int range) {
        this.ground = ground;
        this.goal = goal;
        this.toGoal = distances(goal, range);
        this.cost = costs();
    }

    /** What to do next: prod it this way now, or first get to the tile to prod it from. */
    static class Move {
        final WorldPoint stand;
        final int dx;
        final int dy;
        final boolean prod;

        Move(WorldPoint stand, int dx, int dy, boolean prod) {
            this.stand = stand;
            this.dx = dx;
            this.dy = dy;
            this.prod = prod;
        }
    }

    /**
     * Prodding again while it walks makes it go on for as long as wanted, so a run can be any length from four tiles.
     *
     * @param landing where it will stop by itself
     * @param last    the way it was prodded last, or null
     * @return null when it can't be moved at all
     */
    Move decide(WorldPoint animal, WorldPoint landing, Move last, WorldPoint player) {
        if (last != null && !landing.equals(animal) && isBehind(player, animal, last.dx, last.dy)
                && runCost(animal, new int[]{last.dx, last.dy}) < animal.distanceTo(landing) + costFrom(landing)) {
            return new Move(stand(animal, new int[]{last.dx, last.dy}), last.dx, last.dy, true);
        }
        WorldPoint stand = distanceLeft(landing) <= NEAR ? standForLastPush(landing, 1) : standFor(landing, player);
        if (stand == null) {
            return null;
        }
        int dx = landing.getX() - stand.getX(), dy = landing.getY() - stand.getY();
        return new Move(stand, dx, dy, isBehind(player, animal, dx, dy));
    }

    /** The tile to prod from, or null when the animal can't be pushed at all. */
    WorldPoint standFor(WorldPoint animal, WorldPoint player) {
        Map<WorldPoint, Integer> walk = distances(player, 2 * PUSH + 4);
        return IntStream.range(0, PUSH_WAYS).filter(i -> canPush(animal, WAYS[i])).mapToObj(i -> {
                    int moved = landing(animal, WAYS[i][0], WAYS[i][1]).distanceTo(animal);
                    if (moved == 0) {
                        return null;
                    }
                    // Without a plan, the push that moves it furthest is the best way out.
                    double run = Math.min(runCost(animal, WAYS[i]), UNKNOWN + 50 - moved);
                    WorldPoint stand = stand(animal, WAYS[i]);
                    return Map.entry(stand, run + walk.getOrDefault(stand, 50) / 2.0);
                })
                .filter(Objects::nonNull)
                .min(Comparator.comparingDouble(Map.Entry::getValue)).map(Map.Entry::getKey).orElse(null);
    }

    /** The cheapest place to let it stop when prodded this way from here, and the rest of the way from there. */
    private double runCost(WorldPoint animal, int[] way) {
        return cheapestStop(run(animal, way).stream().mapToDouble(this::costFrom).toArray());
    }

    /** The prods can't be timed exactly, so away from obstacles it may stop a tile early or late. */
    private static double cheapestStop(double[] after) {
        int last = after.length - 1;
        double best = last < 0 ? UNKNOWN : last + 1 + after[last];
        for (int i = PUSH - 1; i < last; i++) {
            best = Math.min(best, i + 1 + (after[i - 1] + 2 * after[i] + after[i + 1]) / 4);
        }
        return best;
    }

    /** The tiles it passes when prodded on and on, up to an obstacle or the goal. */
    private List<WorldPoint> run(WorldPoint animal, int[] way) {
        List<WorldPoint> tiles = new ArrayList<>();
        WorldPoint at = animal;
        while (tiles.size() < LONGEST_RUN && ground.canStep(at.getX(), at.getY(), way[0], way[1])) {
            at = new WorldPoint(at.getX() + way[0], at.getY() + way[1], at.getPlane());
            tiles.add(at);
            if (distanceLeft(at) <= NEAR) {
                break; // one more prod sends it in, even while it walks past
            }
        }
        return tiles;
    }

    double costFrom(WorldPoint animal) {
        return cost.getOrDefault(animal, (double) UNKNOWN);
    }

    /** Close to the goal, one more push sends it over the gate, once it is in the gate's row. */
    WorldPoint standForLastPush(WorldPoint animal, int dx) {
        WorldPoint behind = stand(animal, new int[]{dx, 0});
        WorldPoint beside = stand(animal, new int[]{0, Integer.signum(goal.getY() - animal.getY())});
        return animal.getY() == goal.getY() || !toGoal.containsKey(beside) ? behind : beside;
    }

    /** Whether a player coming straight at the animal from here pushes it this way. */
    boolean isBehind(WorldPoint player, WorldPoint animal, int dx, int dy) {
        int x = player.getX(), y = player.getY();
        for (int i = 0; i < 2 * PUSH && ground.canStep(x, y, dx, dy); i++) {
            x += dx;
            y += dy;
            if (x == animal.getX() && y == animal.getY()) {
                return true;
            }
        }
        return false;
    }

    /** From the other side of a fence the prod doesn't reach. */
    private boolean canPush(WorldPoint animal, int[] way) {
        WorldPoint stand = stand(animal, way);
        return toGoal.containsKey(stand) && ground.canStep(stand.getX(), stand.getY(), way[0], way[1]);
    }

    private static WorldPoint stand(WorldPoint animal, int[] way) {
        return new WorldPoint(animal.getX() - way[0], animal.getY() - way[1], animal.getPlane());
    }

    /** For every tile, about how many game ticks it takes from there. Improved round by round until it settles. */
    private Map<WorldPoint, Double> costs() {
        List<WorldPoint> tiles = new ArrayList<>(toGoal.keySet());
        Map<WorldPoint, Integer> index = new HashMap<>();
        for (WorldPoint tile : tiles) {
            index.put(tile, index.size());
        }
        double[] cost = new double[tiles.size() + 1];
        Arrays.fill(cost, UNKNOWN);
        List<int[][]> runs = new ArrayList<>();
        for (int t = 0; t < tiles.size(); t++) {
            WorldPoint tile = tiles.get(t);
            if (toGoal.get(tile) <= NEAR) {
                cost[t] = 0;
            }
            runs.add(toGoal.get(tile) <= NEAR ? new int[0][] : Arrays.stream(WAYS, 0, PUSH_WAYS).filter(way -> canPush(tile, way))
                    .map(way -> run(tile, way).stream().mapToInt(to -> index.getOrDefault(to, tiles.size())).toArray())
                    .filter(run -> run.length > 0).toArray(int[][]::new));
        }
        boolean better = true;
        for (int round = 0; round < 200 && better; round++) {
            better = false;
            for (int t = 0; t < tiles.size(); t++) {
                for (int[] run : runs.get(t)) {
                    double through = TURN + cheapestStop(Arrays.stream(run).mapToDouble(to -> cost[to]).toArray());
                    if (through < cost[t] - 0.1) {
                        cost[t] = through;
                        better = true;
                    }
                }
            }
        }
        Map<WorldPoint, Double> found = new HashMap<>();
        index.forEach((tile, t) -> found.put(tile, cost[t]));
        return found;
    }

    WorldPoint landing(WorldPoint animal, int dx, int dy) {
        int x = animal.getX(), y = animal.getY();
        for (int i = 0; i < PUSH && ground.canStep(x, y, dx, dy); i++) {
            x += dx;
            y += dy;
        }
        return new WorldPoint(x, y, animal.getPlane());
    }

    int distanceLeft(WorldPoint animal) {
        return toGoal.getOrDefault(animal, Integer.MAX_VALUE);
    }

    private Map<WorldPoint, Integer> distances(WorldPoint from, int range) {
        Map<WorldPoint, Integer> seen = new HashMap<>(Map.of(from, 0));
        ArrayDeque<WorldPoint> queue = new ArrayDeque<>(seen.keySet());
        while (!queue.isEmpty()) {
            WorldPoint at = queue.remove();
            int next = seen.get(at) + 1;
            for (int[] way : WAYS) {
                WorldPoint to = new WorldPoint(at.getX() + way[0], at.getY() + way[1], at.getPlane());
                if (next <= range && !seen.containsKey(to) && ground.canStep(at.getX(), at.getY(), way[0], way[1])) {
                    seen.put(to, next);
                    queue.add(to);
                }
            }
        }
        return seen;
    }
}
