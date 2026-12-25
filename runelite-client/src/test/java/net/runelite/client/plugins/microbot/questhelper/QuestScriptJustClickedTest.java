package net.runelite.client.plugins.microbot.questhelper;

import net.runelite.client.plugins.microbot.questhelper.steps.ObjectStep;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;

public class QuestScriptJustClickedTest
{
	@Test
	public void onlyTheStepJustUsedWaitsForTheQuestToMoveOn()
	{
		QuestScript script = new QuestScript();
		ObjectStep lever = mock(ObjectStep.class);

		assertFalse(script.isJustClicked(lever, 1_000));
		script.noteClicked(lever, 1_000);
		assertTrue(script.isJustClicked(lever, 5_000));
		assertFalse(script.isJustClicked(mock(ObjectStep.class), 5_000));
		assertFalse(script.isJustClicked(lever, 60_000));
	}
}
