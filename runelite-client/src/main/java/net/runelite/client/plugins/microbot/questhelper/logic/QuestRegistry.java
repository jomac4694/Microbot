package net.runelite.client.plugins.microbot.questhelper.logic;

import net.runelite.api.Quest;

import java.util.HashMap;
import java.util.Map;

/**
 * Registry for all quests
 */
public class QuestRegistry {
    private static final Map<Integer, IQuest> QUEST_MAP = new HashMap<>();

    static {
        QUEST_MAP.put(Quest.ROMEO__JULIET.getId(), new RomeoAndJuliet());
        QUEST_MAP.put(Quest.RUNE_MYSTERIES.getId(), new RuneMysteries());
        QUEST_MAP.put(Quest.PIRATES_TREASURE.getId(), new PiratesTreasure());
        QUEST_MAP.put(Quest.WITCHS_HOUSE.getId(), new WitchsHouse());
        QUEST_MAP.put(Quest.WATERFALL_QUEST.getId(), new WaterfallQuest());
        QUEST_MAP.put(Quest.THE_TOURIST_TRAP.getId(), new TouristTrap());
        QUEST_MAP.put(Quest.SHEEP_HERDER.getId(), new SheepHerder());
        QUEST_MAP.put(Quest.PRIEST_IN_PERIL.getId(), new PriestInPeril());
        QUEST_MAP.put(Quest.DEMON_SLAYER.getId(), new DemonSlayer());
        QUEST_MAP.put(Quest.NATURE_SPIRIT.getId(), new NatureSpirit());
        QUEST_MAP.put(Quest.ICTHLARINS_LITTLE_HELPER.getId(), new IcthlarinsLittleHelper());
        QUEST_MAP.put(Quest.TRIBAL_TOTEM.getId(), new TribalTotem());
        QUEST_MAP.put(Quest.A_TAIL_OF_TWO_CATS.getId(), new TailOfTwoCats());
        QUEST_MAP.put(Quest.DEATH_PLATEAU.getId(), new DeathPlateau());

    }

    /**
     * Get the quest implementation for the given quest id
     * @param questId
     * @return
     */
    public static IQuest getQuest(int questId) {
        IQuest quest = QUEST_MAP.getOrDefault(questId, null);
        return quest;
    }
}
