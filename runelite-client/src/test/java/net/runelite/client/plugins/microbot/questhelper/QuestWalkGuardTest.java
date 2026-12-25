package net.runelite.client.plugins.microbot.questhelper;

import java.util.Set;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class QuestWalkGuardTest {
    private static final Set<WorldPoint> SLAVE = Set.of(new WorldPoint(3302, 3027, 0));
    private final QuestWalkGuard guard = new QuestWalkGuard();

    @Test
    public void dropsTheWalkWhenTheQuestMovesOn() {
        assertNull(guard.reasonToDrop("Talk to the slave", true, SLAVE, 29));
        assertEquals("step-changed", guard.reasonToDrop("Bend the window", true, SLAVE, 29));
        assertNull(guard.reasonToDrop("Bend the window", true, SLAVE, 29));
    }

    @Test
    public void aFewStepsDontBecomeATripAcrossTheMap() {
        assertNull(guard.reasonToDrop("Talk to the slave", true, SLAVE, 9));
        assertNull(guard.reasonToDrop("Talk to the slave", true, SLAVE, 60));
        assertEquals("route-grew", guard.reasonToDrop("Talk to the slave", true, SLAVE, 816));
        assertEquals("also when it is asked for again", "route-grew",
                guard.reasonToDrop("Talk to the slave", true, SLAVE, 816));
    }

    @Test
    public void aLongTripIsFineWhenItWasLongFromTheStart() {
        assertNull(guard.reasonToDrop("Talk to the slave", true, SLAVE, 0));
        assertNull(guard.reasonToDrop("Talk to the slave", true, SLAVE, 816));
        assertNull(guard.reasonToDrop("Talk to the slave", true, SLAVE, 900));
    }
}
