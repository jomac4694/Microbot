package net.runelite.client.plugins.microbot.agentserver.handler;

import net.runelite.api.Client;
import net.runelite.api.HintArrowType;
import net.runelite.api.NPC;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class StateHandlerHintArrowTest {
	private final Client client = mock(Client.class);

	@Test
	public void noArrow() {
		assertNull(StateHandler.hintArrow(client));
	}

	@Test
	public void tileArrow() {
		when(client.hasHintArrow()).thenReturn(true);
		when(client.getHintArrowType()).thenReturn(HintArrowType.COORDINATE);
		when(client.getHintArrowPoint()).thenReturn(new WorldPoint(3072, 3090, 0));
		Map<String, Object> arrow = StateHandler.hintArrow(client);
		assertEquals("TILE", arrow.get("type"));
		assertEquals(Map.of("x", 3072, "y", 3090, "plane", 0), arrow.get("position"));
	}

	@Test
	public void npcArrow() {
		NPC npc = mock(NPC.class);
		when(npc.getName()).thenReturn("Quest Guide");
		when(npc.getWorldLocation()).thenReturn(new WorldPoint(3086, 3122, 0));
		when(client.hasHintArrow()).thenReturn(true);
		when(client.getHintArrowType()).thenReturn(HintArrowType.NPC);
		when(client.getHintArrowNpc()).thenReturn(npc);
		assertEquals("Quest Guide", StateHandler.hintArrow(client).get("name"));
	}
}
