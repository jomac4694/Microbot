package net.runelite.client.plugins.microbot.agentserver.handler;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ObjectHandlerNamedTest {

	@Test
	public void unnamedSceneryIsRecognised() {
		assertTrue(ObjectHandler.isNamed("Door"));
		assertFalse(ObjectHandler.isNamed("null"));
		assertFalse(ObjectHandler.isNamed(" "));
		assertFalse(ObjectHandler.isNamed(null));
	}
}
