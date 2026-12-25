package net.runelite.client.plugins.microbot.questhelper;

import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class QuestScriptLongTripTest
{
	private static final WorldPoint EXCHANGE = new WorldPoint(3165, 3487, 0);

	@Test
	public void acrossTheMapIsLong()
	{
		assertTrue(QuestScript.isLongTrip(EXCHANGE, new WorldPoint(2565, 3199, 0)));
		assertFalse(QuestScript.isLongTrip(EXCHANGE, new WorldPoint(3213, 3424, 0)));
	}

	@Test
	public void aCaveBelowIsNear()
	{
		assertFalse(QuestScript.isLongTrip(EXCHANGE, new WorldPoint(3165, 9887, 0)));
		assertTrue(QuestScript.isLongTrip(EXCHANGE, new WorldPoint(2565, 9599, 0)));
		assertFalse(QuestScript.isLongTrip(null, EXCHANGE));
	}
}
