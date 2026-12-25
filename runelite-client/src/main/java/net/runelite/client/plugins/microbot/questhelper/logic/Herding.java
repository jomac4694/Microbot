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

    static final int PUSH = 4;
    static final int NEAR = 2; // this close to the goal is there
    private static final int[][] WAYS = {{0, 1}, {0, -1}, {1, 0}, {-1, 0}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    /** The player always steps to a straight side of the animal first, so a diagonal push doesn't exist. */
    private static final int PUSH_WAYS = 4;

    private final Ground ground;
    private final WorldPoint goal;
    private final Map<WorldPoint, Integer> toGoal;
    private final Map<WorldPoint, Integer> prods;

    Herding(Ground ground, WorldPoint goal, int range) {
        this.ground = ground;
        this.goal = goal;
        this.toGoal = distances(goal, range);
        this.prods = countProds();
    }

    /** The tile to prod from, or null when the animal can't be pushed at all. */
    WorldPoint standFor(WorldPoint animal, WorldPoint player) {
        Map<WorldPoint, Integer> walk = distances(player, 2 * PUSH + 4);
        return IntStream.range(0, PUSH_WAYS).mapToObj(i -> {
                    WorldPoint stand = stand(animal, WAYS[i]);
                    Integer left = prods.get(landing(animal, WAYS[i][0], WAYS[i][1]));
                    int moved = landing(animal, WAYS[i][0], WAYS[i][1]).distanceTo(animal);
                    if (moved == 0 || !canPush(animal, WAYS[i])) {
                        return null;
                    }
                    // A prod costs about as much time as walking eight tiles. From a tight spot without a plan,
                    // the push that moves it furthest is the best way out.
                    return Map.entry(stand, (left == null ? 10_000 - 100 * moved : 8 * left) + walk.getOrDefault(stand, 50));
                })
                .filter(Objects::nonNull)
                .min(Comparator.comparingInt(Map.Entry::getValue)).map(Map.Entry::getKey).orElse(null);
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

    /** For every tile, how many prods it takes from there. Counted back from the goal. */
    private Map<WorldPoint, Integer> countProds() {
        Map<WorldPoint, List<WorldPoint>> pushedFrom = new HashMap<>();
        Map<WorldPoint, Integer> count = new HashMap<>();
        for (Map.Entry<WorldPoint, Integer> tile : toGoal.entrySet()) {
            if (tile.getValue() <= NEAR) {
                count.put(tile.getKey(), 0);
            }
            for (int[] way : Arrays.copyOf(WAYS, PUSH_WAYS)) {
                if (canPush(tile.getKey(), way)) {
                    pushedFrom.computeIfAbsent(landing(tile.getKey(), way[0], way[1]), k -> new ArrayList<>()).add(tile.getKey());
                }
            }
        }
        ArrayDeque<WorldPoint> queue = new ArrayDeque<>(count.keySet());
        while (!queue.isEmpty()) {
            WorldPoint at = queue.remove();
            for (WorldPoint before : pushedFrom.getOrDefault(at, List.of())) {
                if (count.putIfAbsent(before, count.get(at) + 1) == null) {
                    queue.add(before);
                }
            }
        }
        return count;
    }

    WorldPoint landing(WorldPoint animal, int dx, int dy) {
        int x = animal.getX(), y = animal.getY();
        for (int i = 0; i < PUSH && ground.canStep(x, y, dx, dy); i++) {
            x += dx;
            y += dy;
        }
        return new WorldPoint(x, y, animal.getPlane());
    }

    /** False in a dead end, where every side to prod it from is closed or has something behind it. */
    boolean canBeMoved(WorldPoint animal) {
        return IntStream.range(0, PUSH_WAYS).anyMatch(i -> canPush(animal, WAYS[i])
                && !landing(animal, WAYS[i][0], WAYS[i][1]).equals(animal));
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
