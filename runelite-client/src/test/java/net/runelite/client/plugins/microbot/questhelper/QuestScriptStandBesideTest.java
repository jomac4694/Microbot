package net.runelite.client.plugins.microbot.questhelper;

import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class QuestScriptStandBesideTest
{
	private static final WorldPoint PLANT = new WorldPoint(2900, 3474, 0);

	@Test
	public void standsNextToWhatNobodyCanStandOn()
	{
		WorldPoint south = new WorldPoint(2900, 3473, 0);
		assertEquals(south, QuestScript.reachableBeside(PLANT, south::equals));
	}

	@Test
	public void goesStraightToATileThatCanBeReached()
	{
		assertEquals(PLANT, QuestScript.reachableBeside(PLANT, tile -> true));
	}

	@Test
	public void leavesItToTheWalkerWhenNothingCanBeReached()
	{
		assertEquals(PLANT, QuestScript.reachableBeside(PLANT, tile -> false));
	}
}
