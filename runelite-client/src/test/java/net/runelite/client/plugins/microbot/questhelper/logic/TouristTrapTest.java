package net.runelite.client.plugins.microbot.questhelper.logic;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class TouristTrapTest {
    @Test
    public void takesOffEverythingButDesertClothesAtTheGate() {
        String step = "UNEQUIP ALL COMBAT GEAR and enter the camp.";
        for (String name : new String[]{"Staff of fire", "Slave shirt", "Leather gloves"}) {
            assertTrue(name, TouristTrap.notAllowed(step).test(name));
        }
        for (String name : new String[]{"Desert shirt", "Desert robe", "Desert boots"}) {
            assertFalse(name, TouristTrap.notAllowed(step).test(name));
        }
    }

    @Test
    public void picksTheLockWhenNoGuardLooksButDoesNotWaitForever() {
        assertTrue(TouristTrap.mustWait(true, 0));
        assertFalse(TouristTrap.mustWait(false, 0));
        assertFalse(TouristTrap.mustWait(true, 30_000));
    }

    @Test
    public void noWeaponAnywhereAfterTheCaptain() {
        String step = "Talk to Captain Siad about sailing to distract him.";
        assertTrue(TouristTrap.notAllowed(step).test("Staff of fire"));
        assertFalse(TouristTrap.notAllowed(step).test("Slave robe"));
        assertNull(TouristTrap.notAllowed("Talk to the Mercenary Captain outside the Desert Mining Camp."));
    }

    @Test
    public void alsoInsideTheCamp() {
        assertTrue(TouristTrap.notAllowed("Talk to the Male Slave to the east to trade your robes.").test("Staff of fire"));
    }

    @Test
    public void takesOffSlaveClothesToLeave() {
        String step = "UNEQUIP THE SLAVE CLOTHES and leave the camp.";
        assertTrue(TouristTrap.notAllowed(step).test("Slave robe"));
        assertFalse(TouristTrap.notAllowed(step).test("Desert boots"));
    }

    @Test
    public void leavesClothesAloneInTheMine() {
        assertFalse(TouristTrap.notAllowed("Equip the slave clothes, and enter the mine door in the north east of the camp.").test("Slave shirt"));
        assertFalse(TouristTrap.isInTheDesert("Follow the cave around and talk to a guard guarding the deeper cave."));
        assertTrue(TouristTrap.isInTheDesert("Kill the Mercenary Captain outside the Desert Mining Camp."));
    }
}
