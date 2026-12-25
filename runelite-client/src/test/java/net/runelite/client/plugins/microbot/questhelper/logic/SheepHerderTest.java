package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.NpcID;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SheepHerderTest {
    private static final Herding.Ground GROUND = SheepHerder.ground();

    /**
     * Tick by tick on the real map: the player runs two tiles and the sheep walks one, a prod comes every other tick
     * at best and sometimes late, and a sheep that stands still sometimes wanders. The starts are where real ones stood.
     */
    @Test
    public void everySheepReachesTheGateWithoutLongWaits() {
        long begin = System.currentTimeMillis();
        Herding herding = new Herding(GROUND, SheepHerder.GATE, SheepHerder.RANGE);
        System.out.println("HERD planned in " + (System.currentTimeMillis() - begin) + " ms");
        int longest = 0, longestWait = 0;
        int[][] starts = {{2609, 3389}, {2611, 3391}, {2620, 3368}, {2622, 3366}, {2606, 3345}, {2608, 3345}, {2612, 3343},
                {2615, 3348}, {2569, 3383}, {2560, 3392}, {2569, 3386}};
        for (int[] start : starts) {
            for (int seed = 0; seed < 25; seed++) {
                Random random = new Random(seed);
                WorldPoint sheep = new WorldPoint(start[0], start[1], 0), landing = sheep;
                WorldPoint player = herding.standFor(sheep, sheep);
                Herding.Move last = null, walking = null;
                int ticks = 0, sinceProd = 0;
                while (herding.distanceLeft(sheep) > Herding.NEAR) {
                    assertTrue("too slow from " + start[0] + "," + start[1] + ", now at " + sheep, ++ticks < 400);
                    sinceProd++;
                    if (!sheep.equals(landing)) {
                        sheep = sheep.dx(walking.dx).dy(walking.dy);
                    } else if (random.nextInt(12) == 0) {
                        int wx = random.nextInt(3) - 1, wy = random.nextInt(3) - 1;
                        sheep = landing = GROUND.canStep(sheep.getX(), sheep.getY(), wx, wy) ? sheep.dx(wx).dy(wy) : sheep;
                    }
                    Herding.Move move = herding.decide(sheep, landing, last, player);
                    if (move == null) {
                        continue; // boxed in: the script takes another one, here it wanders off again
                    }
                    WorldPoint to = move.prod ? sheep.dx(-move.dx).dy(-move.dy) : move.stand;
                    player = run(player, to);
                    if (move.prod && player.equals(to) && sinceProd >= 2 && random.nextInt(4) > 0) {
                        longestWait = Math.max(longestWait, sinceProd);
                        sinceProd = 0;
                        last = walking = move;
                        landing = herding.landing(sheep, move.dx, move.dy);
                    }
                }
                longest = Math.max(longest, ticks);
            }
        }
        System.out.println("HERD longest way " + longest + " ticks, longest wait " + longestWait);
    }

    /** Two steps along the shortest way. */
    private static WorldPoint run(WorldPoint from, WorldPoint to) {
        for (int step = 0; step < 2 && !from.equals(to); step++) {
            Map<WorldPoint, WorldPoint> next = new HashMap<>(Map.of(to, to));
            ArrayDeque<WorldPoint> queue = new ArrayDeque<>(next.keySet());
            while (!queue.isEmpty() && !next.containsKey(from) && next.size() < 5_000) {
                WorldPoint at = queue.remove();
                for (int i = 0; i < 9; i++) {
                    WorldPoint before = at.dx(i / 3 - 1).dy(i % 3 - 1);
                    if (!next.containsKey(before) && GROUND.canStep(before.getX(), before.getY(), 1 - i / 3, 1 - i % 3)) {
                        next.put(before, at);
                        queue.add(before);
                    }
                }
            }
            from = next.getOrDefault(from, from);
        }
        return from;
    }

    @Test
    public void theLastPushGoesTowardsTheGate() {
        Herding herding = new Herding(GROUND, SheepHerder.GATE, SheepHerder.RANGE);
        assertEquals(new WorldPoint(2593, 3362, 0), herding.standForLastPush(new WorldPoint(2594, 3362, 0), 1));
        assertEquals(new WorldPoint(2593, 3365, 0), herding.standForLastPush(new WorldPoint(2593, 3364, 0), 1));
    }

    /** As the real sheep did: prodding from a corner turned into a straight push. */
    @Test
    public void onlyPushesStraight() {
        Herding herding = new Herding(GROUND, SheepHerder.GATE, SheepHerder.RANGE);
        for (WorldPoint sheep : new WorldPoint[]{new WorldPoint(2574, 3392, 0), new WorldPoint(2580, 3387, 0), new WorldPoint(2561, 3389, 0)}) {
            WorldPoint stand = herding.standFor(sheep, sheep);
            assertEquals(1, Math.abs(sheep.getX() - stand.getX()) + Math.abs(sheep.getY() - stand.getY()));
        }
    }

    /** The red sheep that had trees on three sides, and the ones beside it. */
    @Test
    public void knowsWhichSheepToLeaveAlone() {
        Herding herding = new Herding(GROUND, SheepHerder.GATE, SheepHerder.RANGE);
        double beside = herding.costFrom(new WorldPoint(2608, 3345, 0));
        assertEquals(Herding.UNKNOWN, herding.costFrom(new WorldPoint(2610, 3348, 0)), 0);
        // One tile wide, so it only goes up and down in there.
        assertTrue(herding.costFrom(new WorldPoint(2616, 3344, 0)) > beside + SheepHerder.WORTH_CHANGING);
        assertTrue(beside < 100);
    }

    @Test
    public void prodsAgainFromStraightBehind() {
        Herding herding = new Herding(GROUND, SheepHerder.GATE, SheepHerder.RANGE);
        WorldPoint sheep = new WorldPoint(2566, 3392, 0);
        assertTrue(herding.isBehind(new WorldPoint(2561, 3392, 0), sheep, 1, 0));
        assertFalse(herding.isBehind(new WorldPoint(2561, 3391, 0), sheep, 1, 0));
        assertFalse(herding.isBehind(new WorldPoint(2570, 3392, 0), sheep, 1, 0));
    }

    @Test
    public void readsTheColourFromTheStep() {
        assertEquals(NpcID.HERDER_PLAGUESHEEP_3, SheepHerder.colourOf("Prod one of the blue sheep north west of the enclosure"));
        assertEquals(-1, SheepHerder.colourOf("Feed the sheep the sheep feed."));
    }
}
