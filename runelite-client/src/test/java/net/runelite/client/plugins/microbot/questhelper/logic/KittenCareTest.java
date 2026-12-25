package net.runelite.client.plugins.microbot.questhelper.logic;

import net.runelite.client.plugins.microbot.questhelper.logic.KittenCare.Do;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class KittenCareTest {
    @Test
    public void aKittenWalksAlongOnlyWhenSafeAndFed() {
        assertEquals(Do.SET_DOWN, KittenCare.decide(true, true, true, false, false));
        assertEquals(Do.NOTHING, KittenCare.decide(true, true, false, true, false));
        assertEquals(Do.NOTHING, KittenCare.decide(true, false, true, false, false));
        assertEquals(Do.NOTHING, KittenCare.decide(false, true, true, false, false));
        assertEquals(Do.PICK_UP, KittenCare.decide(true, false, false, true, false));
        assertEquals(Do.PICK_UP, KittenCare.decide(false, true, false, true, false));
    }

    @Test
    public void aGrownCatStaysInTheBag() {
        assertEquals(Do.PICK_UP, KittenCare.decide(true, true, false, false, true));
        assertEquals(Do.NOTHING, KittenCare.decide(true, true, false, false, false));
        assertTrue(KittenCare.isKitten("Pet kitten"));
        assertFalse(KittenCare.isKitten("Pet cat"));
    }
}
