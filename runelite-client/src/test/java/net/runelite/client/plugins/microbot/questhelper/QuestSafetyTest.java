package net.runelite.client.plugins.microbot.questhelper;

import java.util.Set;
import net.runelite.client.plugins.microbot.questhelper.QuestSafetyScript.Do;
import net.runelite.client.plugins.microbot.supplies.QuestSupplies.Strike;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class QuestSafetyTest {
    @Test
    public void eatsAtHalfHealthAndLeavesWithoutFood() {
        assertEquals(Do.NOTHING, QuestSafetyScript.next(15, 29, true));
        assertEquals(Do.EAT, QuestSafetyScript.next(14, 29, true));
        assertEquals(Do.ESCAPE, QuestSafetyScript.next(14, 29, false));
        assertEquals("not known yet while logging in", Do.NOTHING, QuestSafetyScript.next(0, 29, false));
        assertEquals(Do.NOTHING, QuestSafetyScript.next(0, 0, false));
    }

    @Test
    public void castsTheBestStrikeItHasAStaffFor() {
        assertEquals(Strike.FIRE, QuestGear.strike(17, Set.of("staff of earth", "staff of fire")));
        assertEquals(Strike.EARTH, QuestGear.strike(17, Set.of("staff of earth")));
        assertEquals(Strike.EARTH, QuestGear.strike(12, Set.of("staff of earth", "staff of fire")));
        assertEquals(Strike.FIRE, QuestGear.strike(17, Set.of()));
        assertEquals(Strike.AIR, QuestGear.strike(1, Set.of("staff of fire")));
    }

    @Test
    public void banksOnlyWhatNothingNeeds() {
        Set<String> needed = Set.of("rope", "bucket of water");
        assertTrue(QuestLeftovers.isLeftover("Burnt meat", needed, n -> true));
        for (String kept : new String[]{"Rope", "Ropes", "Lobster", "Coins", "Air rune", "Staff of fire", "Iron scimitar",
                "Pure essence", "Bones", "Prayer potion(2)", "Varrock teleport", "Pet kitten"}) {
            assertFalse(kept, QuestLeftovers.isLeftover(kept, needed, n -> true));
        }
        assertFalse("may be a quest item", QuestLeftovers.isLeftover("Diary", needed, n -> false));
    }
}
