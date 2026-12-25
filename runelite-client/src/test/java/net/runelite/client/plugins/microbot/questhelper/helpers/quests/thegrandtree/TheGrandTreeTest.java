package net.runelite.client.plugins.microbot.questhelper.helpers.quests.thegrandtree;

import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TheGrandTreeTest
{
	/** The guards turn everyone away at the main gate once Glough has had the player locked up. */
	@Test
	public void asksFemiOnlyWhileOutsideTheMainGate()
	{
		TheGrandTree quest = new TheGrandTree();
		quest.setupZones();
		assertTrue(quest.outsideMainGate.contains(new WorldPoint(2462, 3382, 0)));
		assertTrue(quest.outsideMainGate.contains(new WorldPoint(2459, 3382, 0)));
		assertFalse(quest.outsideMainGate.contains(new WorldPoint(2461, 3385, 0)));
		assertFalse(quest.outsideMainGate.contains(new WorldPoint(2459, 3409, 0)));
	}
}
