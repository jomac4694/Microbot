package net.runelite.client.plugins.microbot.questhelper.logic;

import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class WitchGardenTest {
    private static final int[] GAPS = {2909, 2916, 2923, 2929};

    /** Hedges with gaps: a straight line from the witch only gets through where it crosses the hedge at a gap. */
    private static boolean[][][] garden() {
        boolean[][][] seen = new boolean[WitchGarden.ROUTE.size()][WitchGarden.EAST - WitchGarden.WEST + 1][3];
        for (int i = 0; i < seen.length; i++) {
            WorldPoint p = WitchGarden.ROUTE.get(i);
            int hedge = p.getY() == 3460 ? 3461 : p.getY() == 3466 ? 3465 : 0;
            if (hedge == 0 || p.getX() > WitchGarden.EAST) continue;
            for (int x = 0; x < seen[i].length; x++) {
                for (int y = 0; y < 3; y++) {
                    double wx = WitchGarden.WEST + x, wy = WitchGarden.SOUTH + y;
                    long crossing = Math.round(wx + (p.getX() - wx) * (hedge - wy) / (p.getY() - wy));
                    for (int gap : GAPS) seen[i][x][y] |= crossing == gap;
                }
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
                stop = garden.next(at, goal, new WorldPoint(witchX, 3463, 0), heading, speed);
                late = delay;
            }
            if (witchX + heading < WitchGarden.WEST || witchX + heading > WitchGarden.EAST) heading = -heading;
            witchX += heading;
            if (late-- <= 0) for (int s = 0; s < speed && at != stop; s++) at += Integer.signum(stop - at);
            if (seen[at][witchX - WitchGarden.WEST][1]) spotted++;
        }
        throw new AssertionError("never got there, stuck at " + WitchGarden.ROUTE.get(at));
    }

    @Test
    public void runsToTheFountainAndTheShedUnseenWhereverTheWitchIs() {
        int[][] trips = {{WitchGarden.HOUSE_DOOR, WitchGarden.FOUNTAIN}, {WitchGarden.FOUNTAIN, WitchGarden.SHED_DOOR},
                {WitchGarden.SHED_DOOR, WitchGarden.HOUSE_DOOR}};
        StringBuilder caughtOn = new StringBuilder();
        for (int[] trip : trips) {
            for (int speed : new int[]{2, 1}) {
                for (int delay : new int[]{0, 1}) {
                    int caught = 0, all = 0;
                    for (int x = WitchGarden.WEST; x <= WitchGarden.EAST; x++) {
                        for (int heading : new int[]{1, -1}) {
                            all++;
                            // walk() fails when it never arrives. Being seen on foot can't always be helped.
                            if (walk(trip[0], trip[1], x, heading, speed, delay) > 0 && speed == 2) caught++;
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
}
