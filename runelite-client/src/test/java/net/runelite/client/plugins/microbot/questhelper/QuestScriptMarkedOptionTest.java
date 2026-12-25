package net.runelite.client.plugins.microbot.questhelper;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class QuestScriptMarkedOptionTest
{
	@Test
	public void clicksWhenTheKeyDidNothing()
	{
		QuestScript script = new QuestScript();

		assertFalse(script.keyWasMissed("[1] Yes.", 10_000L));
		assertFalse(script.keyWasMissed("[1] Yes.", 10_800L));
		assertTrue(script.keyWasMissed("[1] Yes.", 11_600L));
	}

	@Test
	public void aDifferentAnswerStartsAgain()
	{
		QuestScript script = new QuestScript();

		script.keyWasMissed("[1] Yes.", 10_000L);
		script.keyWasMissed("[1] Yes.", 11_000L);
		assertFalse(script.keyWasMissed("[2] I have some blue armour here.", 11_600L));
	}

	@Test
	public void theSameAnswerInALaterMenuStartsAgain()
	{
		QuestScript script = new QuestScript();

		script.keyWasMissed("[1] Yes.", 10_000L);
		assertFalse(script.keyWasMissed("[1] Yes.", 14_000L));
	}
}
