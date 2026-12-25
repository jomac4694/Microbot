package net.runelite.client.plugins.microbot.questhelper;

import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.questhelper.requirements.item.ItemRequirement;
import net.runelite.client.plugins.microbot.questhelper.steps.NpcStep;
import net.runelite.client.plugins.microbot.questhelper.steps.ObjectStep;
import net.runelite.client.plugins.microbot.util.walker.WalkerState;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class QuestScriptDefinedPointItemUseTest
{
	private static final WorldPoint TAI_BWO_WANNAI = new WorldPoint(2795, 3089, 0);

	private final ItemRequirement zadimusCorpse = new ItemRequirement("Zadimus corpse", ItemID.ZQZADIMUSBONES);

	@Test
	public void aStepWithoutAPositionUsesTheObjects()
	{
		WorldPoint cupboard = new WorldPoint(2476, 3465, 1);
		assertEquals(null, QuestScript.stepWorldPoint(new ObjectStep(null, 2434, "")));
		assertEquals(cupboard, QuestScript.pointOrObject(null, cupboard));
		assertEquals(TAI_BWO_WANNAI, QuestScript.pointOrObject(TAI_BWO_WANNAI, cupboard));
		assertEquals(null, QuestScript.pointOrObject(null, null));
	}

	@Test
	public void waitsForTheRestOfATalkThatKeepsStartingOver()
	{
		QuestScript script = new QuestScript();
		NpcStep king = new NpcStep(null, 8019, "Talk to King Narnode deeper in the cave.");
		for (int i = 0; i < 3; i++)
		{
			assertEquals(700, script.talkAgainAfter(king, 700));
		}
		assertEquals(8_000, script.talkAgainAfter(king, 700));
		assertEquals(700, script.talkAgainAfter(new NpcStep(null, 1, "Talk to someone else."), 700));
		NpcStep demon = new NpcStep(null, 2, "Kill the black Demon.");
		for (int i = 0; i < 6; i++)
		{
			assertEquals(700, script.talkAgainAfter(demon, 700));
		}
	}

	@Test
	public void fetchesAnItemThatCannotBeBoughtOnlyWhenTheBankHasEnough()
	{
		assertTrue(QuestScript.isWaitingInBank(java.util.List.of(-1, 1506), 1, id -> id == 1506 ? 1 : 0));
		assertFalse(QuestScript.isWaitingInBank(java.util.List.of(1506), 2, id -> 1));
		assertFalse(QuestScript.isWaitingInBank(java.util.List.of(1506), 1, id -> 0));
		assertFalse(QuestScript.isWaitingInBank(java.util.List.of(1506), 0, id -> 5));
	}

	@Test
	public void takesWhatFitsOfWhatIsHandedOverInParts()
	{
		int priest = net.runelite.api.Quest.PRIEST_IN_PERIL.getId();
		int demon = net.runelite.api.Quest.DEMON_SLAYER.getId();
		assertTrue(QuestScript.isHandedOverInParts(priest, net.runelite.api.gameval.ItemID.BLANKRUNE_HIGH));
		assertTrue(QuestScript.isHandedOverInParts(demon, net.runelite.api.gameval.ItemID.BONES));
		assertFalse(QuestScript.isHandedOverInParts(priest, net.runelite.api.gameval.ItemID.BONES));
		org.junit.Assert.assertEquals(18, QuestScript.partToTake(50, 60, 18));
		org.junit.Assert.assertEquals(7, QuestScript.partToTake(25, 7, 18));
	}

	@Test
	public void recognisesWhomAStepNames()
	{
		assertTrue(QuestScript.isNamedIn(java.util.List.of("Speak to King Roald in Varrock Castle."), "King Roald"));
		assertFalse(QuestScript.isNamedIn(java.util.List.of("Speak to King Roald in Varrock Castle."), "Guard"));
		assertFalse(QuestScript.isNamedIn(java.util.List.of("Talk to the captain and kill him"), "captain"));
	}

	@Test
	public void anErrorDoesNotEndTheLoop()
	{
		new QuestScript().runTracked(() ->
		{
			throw new StackOverflowError();
		});
	}

	@Test
	public void walkStatusNamesTheItem()
	{
		assertEquals("Quest helper: walking to the step location to use Zadimus corpse",
				QuestScript.definedPointWalkStatus(zadimusCorpse));
	}

	@Test
	public void unreachableStatusTellsPlayerToWalkThere()
	{
		assertEquals("Quest helper: can't find a route to where Zadimus corpse must be used. "
						+ "Walk there yourself (see the step text in the Quest Helper panel or follow its arrow on the minimap) and I will continue.",
				QuestScript.definedPointUnreachableStatus(zadimusCorpse));
	}

	@Test
	public void onlyUnreachableWalkAsksPlayerToTakeOver()
	{
		assertEquals(QuestScript.definedPointUnreachableStatus(zadimusCorpse),
				QuestScript.definedPointStatusAfterWalk(WalkerState.UNREACHABLE, zadimusCorpse));
		for (WalkerState state : new WalkerState[]{WalkerState.MOVING, WalkerState.ARRIVED, WalkerState.EXIT})
		{
			assertEquals(QuestScript.definedPointWalkStatus(zadimusCorpse),
					QuestScript.definedPointStatusAfterWalk(state, zadimusCorpse));
		}
	}

	@Test
	public void stepChangeClearsWalkStatus()
	{
		String previous = Microbot.status;
		try
		{
			QuestScript script = new QuestScript();
			Microbot.status = QuestScript.definedPointUnreachableStatus(zadimusCorpse);
			script.clearDefinedPointWalkStatus(null);
			assertEquals("Quest helper: continuing", Microbot.status);

			Microbot.status = "Withdrawing Zadimus corpse x1";
			script.clearDefinedPointWalkStatus(null);
			assertEquals("Withdrawing Zadimus corpse x1", Microbot.status);
		}
		finally
		{
			Microbot.status = previous;
		}
	}

	@Test
	public void recognisesOnlyItsOwnStatuses()
	{
		assertTrue(QuestScript.isDefinedPointWalkStatus(QuestScript.definedPointWalkStatus(zadimusCorpse)));
		assertTrue(QuestScript.isDefinedPointWalkStatus(QuestScript.definedPointUnreachableStatus(zadimusCorpse)));
		assertFalse(QuestScript.isDefinedPointWalkStatus(QuestScript.MANUAL_STEP_STATUS));
		assertFalse(QuestScript.isDefinedPointWalkStatus("Withdrawing Zadimus corpse x1"));
		assertFalse(QuestScript.isDefinedPointWalkStatus(null));
	}

	@Test
	public void farAwayOnSurfaceWalksFirst()
	{
		assertTrue(QuestScript.isAwayFromDefinedPoint(new WorldPoint(3213, 3425, 0), TAI_BWO_WANNAI));
	}

	@Test
	public void undergroundCaveWalksFirst()
	{
		assertTrue(QuestScript.isAwayFromDefinedPoint(new WorldPoint(2934, 9327, 0), TAI_BWO_WANNAI));
	}

	@Test
	public void otherPlaneWalksFirst()
	{
		assertTrue(QuestScript.isAwayFromDefinedPoint(new WorldPoint(2795, 3089, 1), TAI_BWO_WANNAI));
	}

	@Test
	public void justOutsideRangeWalksFirst()
	{
		assertTrue(QuestScript.isAwayFromDefinedPoint(new WorldPoint(2799, 3089, 0), TAI_BWO_WANNAI));
	}

	@Test
	public void nearPointUsesItemInPlace()
	{
		assertFalse(QuestScript.isAwayFromDefinedPoint(new WorldPoint(2798, 3087, 0), TAI_BWO_WANNAI));
		assertFalse(QuestScript.isAwayFromDefinedPoint(TAI_BWO_WANNAI, TAI_BWO_WANNAI));
	}

	@Test
	public void missingPointOrLocationNeverWalks()
	{
		assertFalse(QuestScript.isAwayFromDefinedPoint(new WorldPoint(3213, 3425, 0), null));
		assertFalse(QuestScript.isAwayFromDefinedPoint(null, TAI_BWO_WANNAI));
	}
}
