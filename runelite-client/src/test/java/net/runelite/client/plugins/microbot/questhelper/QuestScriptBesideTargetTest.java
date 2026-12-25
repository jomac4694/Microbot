package net.runelite.client.plugins.microbot.questhelper;

import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class QuestScriptBesideTargetTest
{
	private static final WorldPoint CRATE = new WorldPoint(3310, 3499, 0);

	@Test
	public void onlyTheTileNextToTheTargetCounts()
	{
		assertTrue(QuestScript.isBesideTarget(new WorldPoint(3309, 3499, 0), CRATE));
		assertFalse(QuestScript.isBesideTarget(new WorldPoint(3308, 3499, 0), CRATE));
		assertFalse(QuestScript.isBesideTarget(new WorldPoint(3309, 3499, 1), CRATE));
		assertFalse(QuestScript.isBesideTarget(null, CRATE));
	}
}
