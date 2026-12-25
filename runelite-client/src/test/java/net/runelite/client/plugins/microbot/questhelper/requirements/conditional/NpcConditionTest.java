package net.runelite.client.plugins.microbot.questhelper.requirements.conditional;

import net.runelite.api.NPC;
import net.runelite.api.events.NpcChanged;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class NpcConditionTest {
    private static final int SPIDER = 3997, BEAR = 3998;

    private static NPC npc(int id) {
        NPC npc = mock(NPC.class);
        when(npc.getId()).thenReturn(id);
        return npc;
    }

    @Test
    public void theNextFormStaysInViewWhenTheOldOneLeaves() {
        NpcCondition bear = new NpcCondition(BEAR);
        NPC old = npc(SPIDER);
        bear.checkNpcSpawned(old);
        assertFalse(bear.check(null));
        when(old.getId()).thenReturn(BEAR);
        bear.checkNpcChanged(new NpcChanged(old, null));
        NPC next = npc(BEAR);
        bear.checkNpcSpawned(next);
        bear.checkNpcDespawned(old);
        assertTrue(bear.check(null));
        bear.checkNpcDespawned(next);
        assertFalse(bear.check(null));
    }

    @Test
    public void goneOnceEvenWhenAnnouncedTwice() {
        NpcCondition bear = new NpcCondition(BEAR);
        NPC npc = npc(BEAR);
        bear.checkNpcSpawned(npc);
        bear.checkNpcChanged(new NpcChanged(npc, null));
        bear.checkNpcDespawned(npc);
        assertFalse(bear.check(null));
    }
}
