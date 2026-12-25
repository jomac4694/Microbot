package net.runelite.client.plugins.microbot.util.walker;

import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class SealedRimRetargetGuardTest
{
	private static final WorldPoint PLAYER = new WorldPoint(3276, 3186, 0);
	private static final WorldPoint TANNER = new WorldPoint(3273, 3192, 0);

	@Test
	public void rimOnThePlayerTileWithTheGoalBeyondFinishDistanceIsRejected()
	{
		assertTrue(Rs2Walker.isStationarySealedRim(PLAYER, PLAYER, TANNER, 5));
	}

	@Test
	public void rimElsewhereIsAccepted()
	{
		assertFalse(Rs2Walker.isStationarySealedRim(new WorldPoint(3275, 3188, 0), PLAYER, TANNER, 5));
	}

	@Test
	public void rimOnThePlayerTileBesideTheGoalIsAccepted()
	{
		assertFalse(Rs2Walker.isStationarySealedRim(PLAYER, PLAYER, new WorldPoint(3276, 3187, 0), 0));
	}

	@Test
	public void rimOnThePlayerTileWithinFinishDistanceIsAccepted()
	{
		assertFalse(Rs2Walker.isStationarySealedRim(PLAYER, PLAYER, TANNER, 6));
	}

	@Test
	public void missingInputsAreAccepted()
	{
		assertFalse(Rs2Walker.isStationarySealedRim(null, PLAYER, TANNER, 5));
		assertFalse(Rs2Walker.isStationarySealedRim(PLAYER, null, TANNER, 5));
		assertFalse(Rs2Walker.isStationarySealedRim(PLAYER, PLAYER, null, 5));
	}

	private static final WorldPoint GNOME = new WorldPoint(2524, 3257, 0);
	private static final WorldPoint BEHIND = new WorldPoint(2523, 3259, 0);

	@Test
	public void goesRoundToTheSideWithAView()
	{
		// Both the bars in front of him and a tile beside his side wall can be reached; only the bars let you see him.
		WorldPoint bars = GNOME.dy(-1);
		assertEquals(bars, Rs2Walker.otherSide(GNOME, BEHIND, bars::equals, tile -> true));
		assertEquals(bars, Rs2Walker.otherSide(GNOME, BEHIND, tile -> true, bars::equals));
	}

	@Test
	public void standsAcrossACounter()
	{
		WorldPoint across = GNOME.dx(2);
		assertEquals(across, Rs2Walker.otherSide(GNOME, BEHIND, tile -> true, across::equals));
	}

	@Test
	public void neverGoesBackToWhereItStands()
	{
		assertNull(Rs2Walker.otherSide(GNOME, GNOME.dy(2), tile -> true, GNOME.dy(2)::equals));
		assertNull(Rs2Walker.otherSide(GNOME, BEHIND, tile -> true, tile -> false));
	}
}
