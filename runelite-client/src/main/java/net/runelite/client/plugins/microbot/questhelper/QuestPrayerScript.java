package net.runelite.client.plugins.microbot.questhelper;

import net.runelite.client.plugins.microbot.questhelper.logic.IcthlarinsLittleHelper;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Quest;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.Script;
import net.runelite.client.plugins.microbot.questhelper.questhelpers.QuestHelper;
import net.runelite.client.plugins.microbot.questhelper.steps.QuestStep;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.prayer.Rs2Prayer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;

/**
 * Protect from Melee (from Magic where that hurts more) while Quest Helper plays: in dungeons whose monsters hit too hard, just before known fights,
 * and for a while after a monster hurt the player. It runs beside {@link QuestScript}, which can be busy walking.
 */
@Slf4j
public class QuestPrayerScript extends Script {
    private static final int LEVEL = 43;
    private static final int DRINK_BELOW = 10;
    private static final long AFTER_A_HIT_MS = 20_000;
    private static final int ATTACKER_DISTANCE = 10;

    /** Underground from this far north on the map. The gnomes' dungeon in Waterfall Quest is left out. */
    private static final Map<Quest, Integer> DUNGEONS = Map.of(
            Quest.THE_KNIGHTS_SWORD, 6400,
            Quest.VAMPYRE_SLAYER, 6400,
            Quest.WATERFALL_QUEST, 9700,
            Quest.ICTHLARINS_LITTLE_HELPER, 9100);
    /** Steps in those dungeons behind a door that nothing gets through. */
    private static final Pattern CALM = Pattern.compile("pillars|chalice", Pattern.CASE_INSENSITIVE);

    private static final Map<Quest, List<Fight>> FIGHTS = Map.of(
            Quest.PRIEST_IN_PERIL, List.of(new Fight("temple guardian", new WorldPoint(3405, 9901, 0), 10),
                    new Fight("monk of zamorak", new WorldPoint(3412, 3488, 0), 9)),
            // Black Knights attack on the way in and inside, on every floor
            Quest.BLACK_KNIGHTS_FORTRESS, List.of(new Fight("", new WorldPoint(3020, 3514, 0), 18)),
            Quest.WITCHS_HOUSE, List.of(new Fight("kill all four|attempt to pick up the ball", null, 0)),
            Quest.FIGHT_ARENA, List.of(new Fight("cell door|sammy|kill the|kill bouncer|general khazard",
                    new WorldPoint(2600, 3155, 0), 30)),
            Quest.THE_TOURIST_TRAP, List.of(new Fight("mercenary captain", new WorldPoint(3271, 3029, 0), 12)),
            Quest.THE_GRAND_TREE, List.of(new Fight("black demon|safespot the demon", null, 0)),
            Quest.TREE_GNOME_VILLAGE, List.of(
                    new Fight("crumbled wall|climb the ladder|first orb", new WorldPoint(2505, 3255, 0), 9),
                    new Fight("warlord|orbs of protection", new WorldPoint(2456, 3301, 0), 12)));

    private int lastHealth = Integer.MAX_VALUE;
    private long lastHit = -AFTER_A_HIT_MS;
    private Rs2PrayerEnum praying;

    public boolean run(QuestHelperConfig config, QuestHelperPlugin plugin) {
        mainScheduledFuture = scheduledExecutorService.scheduleWithFixedDelay(() -> {
            try {
                if (!Microbot.isLoggedIn()) {
                    lastHealth = Integer.MAX_VALUE;
                    praying = null; // logging out ends it
                    return;
                }
                if (!config.startStopQuestHelper() && praying == null) {
                    lastHealth = Integer.MAX_VALUE;
                    return;
                }
                if (!super.run()) return;
                QuestHelper quest = plugin.getSelectedQuest();
                boolean needed = config.startStopQuestHelper() && quest != null && isNeeded(quest);
                protect(needed ? prayerFor(quest.getQuest().getId(), Rs2Player.getWorldLocation()) : null);
            } catch (Exception ex) {
                log.warn("Quest prayer check failed", ex);
            }
        }, 0, 400, TimeUnit.MILLISECONDS);
        return true;
    }

    /** Ends the loop, but leaves the script able to run again when the plugin is switched back on. */
    public void stopLoop() {
        if (mainScheduledFuture != null) {
            mainScheduledFuture.cancel(true);
        }
        praying = null;
    }

    /**
     * The monks in Priest in Peril's temple hit up to 10 with magic and 3 without. Its guardian, below, only bites.
     * Of those around Delrith, the dark wizards hurt most.
     */
    static Rs2PrayerEnum prayerFor(int questId, WorldPoint at) {
        if (questId == Quest.ICTHLARINS_LITTLE_HELPER.getId()) {
            return IcthlarinsLittleHelper.prayer();
        }
        return questId == Quest.DEMON_SLAYER.getId()
                || questId == Quest.PRIEST_IN_PERIL.getId() && at != null && at.getY() < 6400
                ? Rs2PrayerEnum.PROTECT_MAGIC : Rs2PrayerEnum.PROTECT_MELEE;
    }

    private boolean isNeeded(QuestHelper quest) {
        if (quest.getQuest().getId() == Quest.NATURE_SPIRIT.getId()) {
            return false; // ghasts hit for 3 at most, and the points are needed to make the swamp bloom
        }
        long now = System.nanoTime() / 1_000_000;
        int health = Rs2Player.getBoostedSkillLevel(Skill.HITPOINTS);
        // Quests also hurt in other ways, like a hand crushed while mending a railing
        if (health < lastHealth && isAttacked()) {
            lastHit = now;
        }
        lastHealth = health;
        QuestStep current = quest.getCurrentStep();
        QuestStep step = current == null ? null : current.getActiveStep();
        String text = step == null || step.getText() == null ? "" : String.join(" ", step.getText());
        return now - lastHit < AFTER_A_HIT_MS || isDangerous(quest.getQuest().getId(), text, Rs2Player.getWorldLocation());
    }

    private static boolean isAttacked() {
        return Microbot.getRs2NpcCache().query().within(ATTACKER_DISTANCE).toList().stream()
                .anyMatch(npc -> npc.isAttackingPlayer());
    }

    private void protect(Rs2PrayerEnum wanted) {
        if ((wanted == null && praying == null) || Rs2Player.getRealSkillLevel(Skill.PRAYER) < LEVEL) {
            return;
        }
        if (wanted != null && Rs2Player.getBoostedSkillLevel(Skill.PRAYER) < DRINK_BELOW
                && Rs2Player.drinkPrayerPotionAt(DRINK_BELOW - 1)) {
            sleepUntil(() -> Rs2Player.getBoostedSkillLevel(Skill.PRAYER) >= DRINK_BELOW, 1_800);
        }
        // Switching one on switches the other off
        Rs2PrayerEnum prayer = wanted != null ? wanted : praying;
        if (Rs2Prayer.isPrayerActive(prayer) != (wanted != null)) {
            Rs2Prayer.toggle(prayer, wanted != null);
        }
        praying = wanted;
    }

    /** Has Protect from Melee to be on before the first hit? */
    static boolean isDangerous(int questId, String step, WorldPoint at) {
        if (at == null) {
            return false;
        }
        boolean dungeon = DUNGEONS.entrySet().stream()
                .anyMatch(d -> d.getKey().getId() == questId && at.getY() > d.getValue());
        return dungeon && !CALM.matcher(step).find()
                || FIGHTS.entrySet().stream().filter(f -> f.getKey().getId() == questId)
                .flatMap(f -> f.getValue().stream()).anyMatch(f -> f.isAhead(step, at));
    }

    private static final class Fight {
        private final Pattern step;
        private final WorldPoint place;
        private final int within;

        private Fight(String step, WorldPoint place, int within) {
            this.step = Pattern.compile(step, Pattern.CASE_INSENSITIVE);
            this.place = place;
            this.within = within;
        }

        private boolean isAhead(String text, WorldPoint at) {
            return step.matcher(text).find() && (place == null
                    || Math.max(Math.abs(at.getX() - place.getX()), Math.abs(at.getY() - place.getY())) <= within);
        }
    }
}
