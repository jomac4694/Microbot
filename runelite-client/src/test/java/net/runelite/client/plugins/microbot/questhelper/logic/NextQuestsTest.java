package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.HashSet;
import java.util.Random;
import net.runelite.api.Quest;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** The parts of Icthlarin's Little Helper, Tribal Totem, A Tail of Two Cats and Death Plateau that need no game. */
public class NextQuestsTest {
    @Test
    public void clickingWhatItSaysTurnsEveryTile() {
        Random random = new Random(7);
        for (int n = 0; n < 40; n++) {
            int tiles = 0;
            for (int i = 0; i < 20; i++) {
                tiles ^= random.nextBoolean() ? IcthlarinPlan.turnedBy(i) : 0;
            }
            int clicks = IcthlarinPlan.solve(tiles);
            assertTrue(clicks >= 0);
            int steps = 0;
            while (tiles != 0) { // as in the game: one click, then look again
                int next = IcthlarinPlan.solve(tiles);
                tiles ^= IcthlarinPlan.turnedBy(Integer.numberOfTrailingZeros(next));
                assertTrue("goes round in circles", ++steps <= 20);
            }
            assertEquals(Integer.bitCount(clicks), steps);
        }
    }

    @Test
    public void aClickTurnsTheTilesAround() {
        assertEquals(4, Integer.bitCount(IcthlarinPlan.turnedBy(0)));
        assertEquals(9, Integer.bitCount(IcthlarinPlan.turnedBy(6)));
    }

    @Test
    public void everyJarHasItsOwnPlace() {
        HashSet<WorldPoint> places = new HashSet<>();
        for (int jar : new int[]{ItemID.ICS_LITTLE_CANOPIC_JAR_LIVER, ItemID.ICS_LITTLE_CANOPIC_JAR_LUNGS,
                ItemID.ICS_LITTLE_CANOPIC_JAR_STOMACH, ItemID.ICS_LITTLE_CANOPIC_JAR_INTESTINES}) {
            assertNotNull(IcthlarinsLittleHelper.placeOf(jar));
            places.add(IcthlarinsLittleHelper.placeOf(jar));
        }
        assertEquals(4, places.size());
    }

    @Test
    public void everyLetterHasItsOwnArrows() {
        assertEquals(46, TribalTotem.arrowFor(0, 'A'));
        assertEquals(47, TribalTotem.arrowFor(0, 'L'));
        assertEquals(53, TribalTotem.arrowFor(3, 'Z'));
    }

    @Test
    public void onlyTheMechanismTakesBalls() {
        assertEquals(5, new HashSet<>(DeathPlateau.BALLS.values()).size());
        assertTrue(DeathPlateau.isBallStep("Work out where to place the red stone on the mechanism."));
        assertFalse(DeathPlateau.isBallStep("Talk to Eohric."));
    }

    @Test
    public void looksForBobEverywhereInTurn() {
        assertEquals(TailOfTwoCats.HAUNTS.get(0), TailOfTwoCats.haunt(TailOfTwoCats.WORLDS_EACH - 1));
        assertEquals(TailOfTwoCats.HAUNTS.get(1), TailOfTwoCats.haunt(TailOfTwoCats.WORLDS_EACH));
        assertEquals(TailOfTwoCats.HAUNTS.get(0), TailOfTwoCats.haunt(TailOfTwoCats.WORLDS_EACH * 3));
    }

    @Test
    public void allFourAreUsed() {
        assertTrue(QuestRegistry.getQuest(Quest.ICTHLARINS_LITTLE_HELPER.getId()) instanceof IcthlarinsLittleHelper);
        assertTrue(QuestRegistry.getQuest(Quest.TRIBAL_TOTEM.getId()) instanceof TribalTotem);
        assertTrue(QuestRegistry.getQuest(Quest.A_TAIL_OF_TWO_CATS.getId()) instanceof TailOfTwoCats);
        assertTrue(QuestRegistry.getQuest(Quest.DEATH_PLATEAU.getId()) instanceof DeathPlateau);
    }
}
