package net.runelite.client.plugins.microbot.questhelper;

import java.util.Arrays;
import java.util.Collections;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.questhelper.questhelpers.QuestHelper;
import net.runelite.client.plugins.microbot.questhelper.steps.DetailedQuestStep;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.mock;

public class QuestScriptSafeSpotTest
{
	private static final WorldPoint SHED = new WorldPoint(2936, 3459, 0);

	@Test
	public void picksTheNearestSpot()
	{
		assertEquals(SHED, QuestScript.safeSpotFor(
			Arrays.asList(new WorldPoint(2926, 3459, 0), SHED), new WorldPoint(2935, 3463, 0)));
	}

	@Test
	public void ignoresSpotsThatAreFarAwayOrOnAnotherFloor()
	{
		WorldPoint here = new WorldPoint(2935, 3463, 0);
		assertNull(QuestScript.safeSpotFor(Arrays.asList(new WorldPoint(2836, 3459, 0), new WorldPoint(2936, 3459, 1)), here));
		assertNull(QuestScript.safeSpotFor(Collections.emptyList(), here));
	}

	@Test
	public void otherMarkedTilesAreNotSafeSpots()
	{
		DetailedQuestStep step = new DetailedQuestStep(mock(QuestHelper.class), "Kill it.");
		step.addTileMarker(new WorldPoint(1, 1, 0), 1);
		step.addSafeSpots(SHED);
		assertEquals(Collections.singletonList(SHED), step.getSafeSpots());
	}
}
