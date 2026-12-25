package net.runelite.client.plugins.microbot.questhelper.logic;

import net.runelite.api.coords.WorldPoint;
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
    public void tellsThePillarRoomFromTheOneThatLooksTheSame() {
        for (int[] at : new int[][]{{2562, 9910}, {2562, 9914}, {2569, 9910}, {2569, 9914}, {2565, 9916}}) {
            assertTrue(WaterfallQuest.isInPillarRoom(new WorldPoint(at[0], at[1], 0)));
        }
        for (int[] at : new int[][]{{2600, 9909}, {2607, 9913}, {2603, 9915}}) {
            assertFalse(WaterfallQuest.isInPillarRoom(new WorldPoint(at[0], at[1], 0)));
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
