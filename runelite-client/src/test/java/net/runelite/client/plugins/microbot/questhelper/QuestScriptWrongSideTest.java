package net.runelite.client.plugins.microbot.questhelper;

import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class QuestScriptWrongSideTest
{
	private static final WorldPoint BY_THE_FENCE = new WorldPoint(3083, 3360, 0);

	@Test
	public void noticesWhenTheWalkKeepsEndingOnTheSameTile()
	{
		QuestScript script = new QuestScript();

		assertFalse(script.isWrongSide(1L, BY_THE_FENCE));
		assertFalse(script.isWrongSide(1L, new WorldPoint(3083, 3360, 0)));
		assertTrue(script.isWrongSide(1L, BY_THE_FENCE));
	}

	@Test
	public void movingOrAnotherObjectStartsAgain()
	{
		QuestScript script = new QuestScript();

		script.isWrongSide(1L, BY_THE_FENCE);
		script.isWrongSide(1L, BY_THE_FENCE);
		assertFalse(script.isWrongSide(1L, new WorldPoint(3084, 3362, 0)));
		script.isWrongSide(1L, new WorldPoint(3084, 3362, 0));
		assertFalse(script.isWrongSide(2L, new WorldPoint(3084, 3362, 0)));
	}
}
