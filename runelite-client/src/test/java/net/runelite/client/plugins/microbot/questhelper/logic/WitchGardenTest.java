package net.runelite.client.plugins.microbot.questhelper.logic;

import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class WitchGardenTest {
    /** Recorded in the game: per tile of the route, the places on her walk she sees it from (bit 0 is the west end). */
    private static final String RECORDED = "0 0 0 0 0 0 0 66 3f f 7 3 70000 1f980 1ffc0 7fe0 "
            + "3ff8 ffc 7ff 33f 7000001 1f98000 1ffc000 7fe000 3ff800 ffc00 7ff00 33f00 1c0 1800000 7c00000 3e00000 "
            + "1f80000 cc0000 0 0 0 0 0 0 0 0 0 0 6600000 7c00000 7000000 6000000 "
            + "4000000 0 19f000 3fc000 7f8000 1fe0000 3fc0000 7980000 0 33e0 7f80 ff00 3fc00 7f800 1f3000 0 "
            + "0 0 c0000 0 0 ";

    private static boolean[][][] garden() {
        String[] tiles = RECORDED.trim().split(" ");
        boolean[][][] seen = new boolean[tiles.length][WitchGarden.EAST - WitchGarden.WEST + 1][3];
        for (int i = 0; i < tiles.length; i++) {
            int bits = Integer.parseInt(tiles[i], 16);
            for (int x = 0; x < seen[i].length; x++) {
                for (int y = 0; y < 3; y++) seen[i][x][y] = (bits >> x & 1) == 1;
            }
        }
        return seen;
    }

    private static final boolean[][][] seen = garden();
    private static final WitchGarden garden = new WitchGarden(seen); // shared, as it remembers its plans

    private static int walk(int from, int goal, int witchX, int heading, int speed, int delay) {
        int at = from, spotted = 0, stop = from, late = 0;
        for (int tick = 1; tick < 400; tick++) {
            if (at == goal) return spotted;
            if (at == stop) {
                if (at != from && !garden.hidden(at)) throw new AssertionError("stopped in the open at " + WitchGarden.ROUTE.get(at));
                stop = garden.next(at, goal, new WorldPoint(witchX, 3463, 0), heading, speed);
                late = delay;
            }
            if (witchX + heading < WitchGarden.WEST || witchX + heading > WitchGarden.EAST) heading = -heading;
            witchX += heading;
            if (late-- <= 0) for (int s = 0; s < speed && at != stop; s++) at += Integer.signum(stop - at);
            if (seen[at][witchX - WitchGarden.WEST][1]) spotted++;
        }
        throw new AssertionError("never got from " + from + " to " + goal + " at speed " + speed + " with delay " + delay + ", stuck at " + WitchGarden.ROUTE.get(at));
    }

    @Test
    public void runsToTheFountainAndTheShedUnseenWhereverTheWitchIs() {
        int[][] trips = {{WitchGarden.HOUSE_DOOR, WitchGarden.FOUNTAIN}, {WitchGarden.FOUNTAIN, WitchGarden.SHED_DOOR},
                {WitchGarden.SHED_DOOR, WitchGarden.HOUSE_DOOR}};
        StringBuilder caughtOn = new StringBuilder();
        for (int[] trip : trips) {
            for (int speed : new int[]{2, 1}) {
                for (int delay : new int[]{0, 1, 2}) {
                    int caught = 0, all = 0;
                    for (int x = WitchGarden.WEST; x <= WitchGarden.EAST; x++) {
                        for (int heading : new int[]{1, -1}) {
                            all++;
                            // walk() fails when it never arrives. Being seen on foot can't always be helped.
                            if (walk(trip[0], trip[1], x, heading, speed, delay) > 0 && (speed == 2 || delay < 2)) caught++;
                        }
                    }
                    if (caught > 0) caughtOn.append("\n").append(trip[0]).append("->").append(trip[1]).append(" speed ").append(speed)
                            .append(" delay ").append(delay).append(": seen in ").append(caught).append(" of ").append(all);
                }
            }
        }
        assertEquals("", caughtOn.toString());
    }

    @Test
    public void readsTheRecording() {
        assertEquals(WitchGarden.ROUTE.size(), seen.length);
        assertEquals(RECORDED.trim(), garden.describe());
    }

    @Test
    public void herWalkTurnsRoundAtTheEnds() {
        assertEquals(WitchGarden.EAST - 1, WitchGarden.predict(WitchGarden.EAST - 1, 1, 2));
        assertEquals(WitchGarden.WEST + 2, WitchGarden.predict(WitchGarden.WEST + 1, -1, 3));
        assertEquals("a full round", 2917, WitchGarden.predict(2917, 1, 52));
    }

    @Test
    public void splitsALongRunIntoShortClicks() {
        assertEquals(10, WitchGarden.clickTowards(0, 60));
        assertEquals(50, WitchGarden.clickTowards(60, 0));
        assertEquals(63, WitchGarden.clickTowards(60, 63));
    }

    @Test
    public void knowsWhereItIs() {
        assertEquals(WitchGarden.SHED_DOOR, WitchGarden.indexOf(new WorldPoint(2933, 3463, 0)));
        assertEquals(-1, WitchGarden.indexOf(new WorldPoint(2904, 3470, 0)));
        assertEquals(69, WitchGarden.ROUTE.size());
    }

    @Test
    public void neverHidesForLong() {
        for (int start = 0; start < WitchGarden.ROUND; start++) {
            int at = 0, tick = 0;
            while (at != WitchGarden.FOUNTAIN) {
                int heading = Math.floorMod(start + tick, WitchGarden.ROUND) < WitchGarden.ROUND / 2 ? 1 : -1;
                int stop = garden.next(at, WitchGarden.FOUNTAIN, new WorldPoint(WitchGarden.place(start + tick), 3463, 0), heading, 2);
                tick += Math.max(1, (Math.abs(stop - at) + 1) / 2);
                at = stop;
                assertTrue("took too long from tick " + start, tick <= 110);
            }
        }
    }
}
