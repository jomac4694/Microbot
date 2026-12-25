package net.runelite.client.plugins.microbot.util.walker;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TransportMessageTest
{
	private final AtomicInteger messages = new AtomicInteger();
	private final AtomicInteger ticks = new AtomicInteger();

	private boolean cross(int climbTicks)
	{
		AtomicInteger climbed = new AtomicInteger();
		return Rs2WalkerTransports.readOnThenCross(() -> messages.get() > 0, messages::decrementAndGet,
			() -> climbed.get() >= climbTicks, () -> {
				ticks.incrementAndGet();
				if (messages.get() == 0)
				{
					climbed.incrementAndGet();
				}
			}, 12);
	}

	@Test
	public void readsEveryMessageAndWaitsForTheCrossing()
	{
		messages.set(2);
		assertTrue(cross(3));
		assertEquals(0, messages.get());
		assertEquals(4, ticks.get());
	}

	@Test
	public void ordinaryObstaclesAreLeftAlone()
	{
		assertFalse(cross(3));
		assertEquals(0, ticks.get());
	}

	@Test
	public void givesUpWhenNothingComesOfIt()
	{
		messages.set(1);
		assertTrue(cross(Integer.MAX_VALUE));
		assertEquals(12, ticks.get());
	}
}
