package net.runelite.client.plugins.microbot.questhelper.logic;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WaterfallQuestTest {
    @Test
    public void leavesBehindWhatTheTombForbids() {
        for (String name : new String[]{"Staff of earth", "Air rune", "Mind rune", "Rune scimitar", "Logs", "Leather gloves",
                "Spade", "Rope", "Falador teleport", "Iron platebody"}) {
            assertFalse(name, WaterfallQuest.isAllowedInTomb(name));
        }
    }

    @Test
    public void keepsWhatIsNeededInside() {
        for (String name : new String[]{"Glarial's pebble", "Glarial's amulet", "Trout", "Prayer potion(4)", "Stamina potion(2)",
                "Games necklace(8)", "Coins"}) {
            assertTrue(name, WaterfallQuest.isAllowedInTomb(name));
        }
    }
}
