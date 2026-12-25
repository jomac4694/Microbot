package net.runelite.client.plugins.microbot.questhelper;

import net.runelite.api.Quest;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class QuestPrayerScriptTest {
    private static void check(boolean wanted, Quest quest, String step, int x, int y) {
        assertEquals(quest + ", " + step, wanted,
                QuestPrayerScript.isDangerous(quest.getId(), step, new WorldPoint(x, y, 0)));
    }

    @Test
    public void praysInDungeonsThatHitTooHard() {
        check(true, Quest.THE_KNIGHTS_SWORD, "Mine blurite ore.", 3050, 9567);
        check(false, Quest.THE_KNIGHTS_SWORD, "Talk to Thurgo.", 3000, 3144);
        check(false, Quest.SHEEP_SHEARER, "Go on.", 3050, 9567);
    }

    @Test
    public void savesPrayerWhereWaterfallQuestIsHarmless() {
        check(false, Quest.WATERFALL_QUEST, "Talk to Golrie.", 2514, 9580);
        check(true, Quest.WATERFALL_QUEST, "Search Glarial's Tomb.", 2542, 9812);
        check(true, Quest.WATERFALL_QUEST, "Enter the west room with the key.", 2575, 9892);
        check(false, Quest.WATERFALL_QUEST, "Use 1 earth, water and air rune on each of the 6 pillars", 2566, 9906);
        check(false, Quest.WATERFALL_QUEST, "Use Glarial's urn on the Chalice", 2603, 9912);
    }

    @Test
    public void praysBeforeAKnownFightButNotOnTheWay() {
        check(true, Quest.FIGHT_ARENA, "Kill Bouncer.", 2602, 3160);
        check(false, Quest.FIGHT_ARENA, "Kill Bouncer.", 2700, 3160);
        check(true, Quest.TREE_GNOME_VILLAGE, "Defeat the warlord.", 2456, 3301);
        check(true, Quest.THE_TOURIST_TRAP, "Kill the Mercenary Captain outside the Desert Mining Camp.", 3271, 3031);
        check(false, Quest.THE_TOURIST_TRAP, "Talk to the Mercenary Captain outside the camp.", 3290, 3100);
        check(true, Quest.THE_GRAND_TREE, "Kill the black Demon. You can safespot from where Glough stands.", 2492, 9865);
        check(false, Quest.THE_GRAND_TREE, "Talk to Glough.", 2476, 3463);
        check(true, Quest.WITCHS_HOUSE, "Kill all four forms.", 2935, 3462);
        check(false, Quest.WITCHS_HOUSE, "Go to the fountain.", 2935, 3462);
    }

    @Test
    public void protectsFromTheGuardianAndTheBlackKnights() {
        check(true, Quest.PRIEST_IN_PERIL, "Kill the Temple Guardian (level 30).", 3405, 9901);
        check(false, Quest.PRIEST_IN_PERIL, "Speak to King Roald in Varrock Castle.", 3222, 3473);
        check(true, Quest.BLACK_KNIGHTS_FORTRESS, "Push the wall to enter a secret room.", 3016, 3514);
        check(false, Quest.BLACK_KNIGHTS_FORTRESS, "Speak to Sir Amik Varze", 2959, 3339);
    }

    @Test
    public void protectsFromTheMonksMagicButFromTheGuardiansBite() {
        check(true, Quest.PRIEST_IN_PERIL, "Kill a Monk of Zamorak (level 30) for a golden key.", 3409, 3488);
        check(false, Quest.PRIEST_IN_PERIL, "Kill a Monk of Zamorak (level 30) for a golden key.", 3390, 3488);
        int quest = Quest.PRIEST_IN_PERIL.getId();
        org.junit.Assert.assertEquals(net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum.PROTECT_MAGIC,
                QuestPrayerScript.prayerFor(quest, new WorldPoint(3409, 3488, 0)));
        org.junit.Assert.assertEquals(net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum.PROTECT_MELEE,
                QuestPrayerScript.prayerFor(quest, new WorldPoint(3405, 9901, 0)));
    }

    @Test
    public void copesWithNoPosition() {
        assertFalse(QuestPrayerScript.isDangerous(Quest.WATERFALL_QUEST.getId(), "", null));
    }

    @Test
    public void theWizardsAroundDelrithUseMagic() {
        org.junit.Assert.assertEquals(net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum.PROTECT_MAGIC,
                QuestPrayerScript.prayerFor(net.runelite.api.Quest.DEMON_SLAYER.getId(), null));
    }
}
