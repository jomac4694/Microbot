package net.runelite.client.plugins.microbot.catcare;

import java.util.Random;
import net.runelite.client.plugins.microbot.catcare.CatCarePlan.Do;
import net.runelite.client.plugins.microbot.catcare.CatCarePlan.View;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CatCarePlanTest {
    private static View following() {
        View v = new View();
        v.kittenFollows = v.near = v.mayFollow = v.mayCollect = v.fish = v.room = true;
        return v;
    }

    @Test
    public void looksAfterItInTime() {
        View v = following();
        assertEquals(Do.NOTHING, CatCarePlan.next(v));
        v.sinceFed = CatCarePlan.FEED_AFTER;
        assertEquals(Do.FEED, CatCarePlan.next(v));
        v.sinceFed = 0;
        v.sincePlayed = CatCarePlan.STROKE_AFTER;
        assertEquals(Do.PLAY, CatCarePlan.next(v));
        v.wool = true;
        assertEquals(Do.NOTHING, CatCarePlan.next(v));
        v.sincePlayed = CatCarePlan.WOOL_AFTER;
        assertEquals(Do.PLAY, CatCarePlan.next(v));
    }

    @Test
    public void keepsItsHandsOffInDangerHoweverLateItIs() {
        View v = following();
        v.sinceFed = v.sincePlayed = Long.MAX_VALUE / 2;
        v.danger = true;
        for (int i = 0; i < 16; i++) {
            v.busy = (i & 1) != 0;
            v.mayFollow = (i & 2) != 0;
            v.grownCatFollows = (i & 4) != 0;
            v.fish = (i & 8) != 0;
            assertEquals(Do.NOTHING, CatCarePlan.next(v));
        }
    }

    @Test
    public void waitsForAWalkOrAConversationToEnd() {
        View v = following();
        v.sinceFed = CatCarePlan.FEED_AFTER;
        v.busy = true;
        assertEquals(Do.NOTHING, CatCarePlan.next(v));
        v.sinceFed = CatCarePlan.FEED_LATE;
        assertEquals("a walk can't make it run away", Do.FEED, CatCarePlan.next(v));
        v.window = true;
        assertEquals(Do.NOTHING, CatCarePlan.next(v));
    }

    @Test
    public void goesInTheBagWhereItIsNotSafeOrThereIsNoFish() {
        View v = following();
        v.mayFollow = false;
        assertEquals(Do.PICK_UP, CatCarePlan.next(v));
        v.room = false;
        assertEquals(Do.NOTHING, CatCarePlan.next(v));
        v.sinceFed = CatCarePlan.FEED_AFTER;
        assertEquals("no room for it, so it still has to eat", Do.FEED, CatCarePlan.next(v));
        v = following();
        v.fish = false;
        assertEquals(Do.PICK_UP, CatCarePlan.next(v));
        v.mayCollect = false;
        assertEquals("the user lets it follow", Do.NOTHING, CatCarePlan.next(v));
    }

    @Test
    public void isSetDownOnlyWithFishAndWhenSafe() {
        View v = following();
        v.kittenFollows = false;
        v.kittenInBag = true;
        assertEquals(Do.SET_DOWN, CatCarePlan.next(v));
        v.fish = false;
        assertEquals(Do.NOTHING, CatCarePlan.next(v));
        v.fish = true;
        v.mayFollow = false;
        assertEquals(Do.NOTHING, CatCarePlan.next(v));
    }

    @Test
    public void aGrownCatGoesInTheBag() {
        View v = following();
        v.kittenFollows = false;
        v.grownCatFollows = true;
        assertEquals(Do.PICK_UP, CatCarePlan.next(v));
        v.kittenInBag = false;
        v.grownCatFollows = false;
        assertEquals(Do.NOTHING, CatCarePlan.next(v));
        assertTrue(CatCare.isKitten("Pet kitten") && CatCare.isKitten("Kitten") && CatCare.isCat("Pet cat"));
        assertFalse(CatCare.isKitten("Pet cat") || CatCare.isCat("Rock golem") || CatCare.isCat(null));
    }

    /** Three hours with fights and walks that come and go, and clicks that miss, by the wiki's rules. */
    @Test
    public void waitsLongerAfterEveryFailure() {
        assertEquals(0, CatCarePlan.pause(0));
        assertEquals(15_000, CatCarePlan.pause(1));
        assertEquals(30_000, CatCarePlan.pause(2));
        assertEquals(120_000, CatCarePlan.pause(4));
        assertEquals(120_000, CatCarePlan.pause(50));
    }

    @Test
    public void remembersTheTimersOverARestart() {
        CatCare.restore("1000,2000,true");
        CatCare.restore("nonsense");
        CatCare.restore("x,1,true");
        assertEquals("1000,2000,true", CatCare.timers());
        CatCare.switchOn(false);
    }

    @Test
    public void leavesItAloneOnAnotherRoofHoweverLateItIs() {
        View v = following();
        v.sinceFed = CatCarePlan.FEED_LATE;
        v.near = false;
        assertEquals(Do.NOTHING, CatCarePlan.next(v));
        v.near = true;
        assertEquals(Do.FEED, CatCarePlan.next(v));
        v.kittenFollows = false;
        v.grownCatFollows = true;
        v.near = false;
        assertEquals(Do.NOTHING, CatCarePlan.next(v));
    }

    @Test
    public void neverLosesOneInThreeHours() {
        for (int seed = 0; seed < 4_000; seed++) {
            Random r = new Random(seed);
            boolean hasWool = seed % 2 == 0;
            View v = following();
            v.sinceFed = CatCarePlan.FEED_AFTER; // unknown at the start
            v.sincePlayed = CatCarePlan.STROKE_AFTER;
            long hungry = 0, lonely = 0, step = 15_000, danger = 0, busy = 0;
            int fish = 0;
            for (long t = 0; t < 3 * 3_600_000L; t += step) {
                danger = danger > 0 ? danger - step : r.nextInt(120) == 0 ? r.nextInt(300) * 1_000L : 0;
                busy = busy > 0 ? busy - step : r.nextInt(8) == 0 ? r.nextInt(240) * 1_000L : 0;
                v.danger = danger > 0;
                v.busy = busy > 0;
                v.near = r.nextInt(3) > 0; // now and then it is still on the roof behind us
                Do what = CatCarePlan.next(v);
                assertTrue(what == Do.NOTHING || !v.danger && v.near);
                boolean hit = r.nextInt(4) > 0;
                if (what == Do.FEED && hit) {
                    v.sinceFed = hungry = 0;
                    fish++;
                } else if (what == Do.PLAY && hit) {
                    v.sincePlayed = lonely = 0;
                    v.wool = hasWool;
                }
                v.sinceFed += step;
                v.sincePlayed += step;
                hungry += step;
                lonely += step;
                assertTrue("hungry, seed " + seed, hungry < 30 * 60_000);
                assertTrue("lonely, seed " + seed, lonely < (v.wool ? 65 : 32) * 60_000L);
            }
            assertTrue("fish " + fish, fish <= 13);
        }
    }

    @Test
    public void fetchesFishOnlyWhereThatDoesNoHarm() {
        View v = following();
        v.fish = false;
        v.mayRefill = true;
        assertEquals("first in the bag, where it doesn't get hungry", Do.PICK_UP, CatCarePlan.next(v));
        v.kittenFollows = false;
        v.kittenInBag = true;
        assertEquals(Do.REFILL, CatCarePlan.next(v));
        v.busy = true;
        assertEquals(Do.NOTHING, CatCarePlan.next(v));
        v.busy = false;
        v.mayRefill = false;
        assertEquals(Do.NOTHING, CatCarePlan.next(v));
        v.mayRefill = v.danger = true;
        assertEquals(Do.NOTHING, CatCarePlan.next(v));
        v.danger = false;
        v.fish = true;
        assertEquals(Do.SET_DOWN, CatCarePlan.next(v));
        v.kittenInBag = v.fish = v.room = false;
        v.kittenFollows = true;
        assertEquals("no room to pick it up", Do.REFILL, CatCarePlan.next(v));
    }
}
