package net.runelite.client.plugins.microbot.questhelper;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Skill;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.Script;
import net.runelite.client.plugins.microbot.supplies.QuestSupplies;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.inventory.Rs2ItemModel;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;
import org.slf4j.event.Level;

/** Eats at half health while Quest Helper plays, which never does. Without food it teleports out and stops the quest. */
@Slf4j
public class QuestSafetyScript extends Script {
    enum Do { NOTHING, EAT, ESCAPE }

    private static final List<String> TABLETS = List.of("Lumbridge teleport", "Varrock teleport", "Falador teleport");

    public boolean run(QuestHelperConfig config, QuestHelperPlugin plugin) {
        mainScheduledFuture = scheduledExecutorService.scheduleWithFixedDelay(() -> {
            try {
                if (!Microbot.isLoggedIn() || !config.startStopQuestHelper() || plugin.getSelectedQuest() == null
                        || !super.run()) {
                    return;
                }
                Optional<Rs2ItemModel> food = food();
                int health = Rs2Player.getBoostedSkillLevel(Skill.HITPOINTS);
                switch (next(health, Rs2Player.getRealSkillLevel(Skill.HITPOINTS), food.isPresent())) {
                    case EAT:
                        eat(food.get(), health);
                        break;
                    case ESCAPE:
                        escape();
                        break;
                    default:
                }
            } catch (Exception ex) {
                log.warn("Quest safety check failed", ex);
            }
        }, 0, 300, TimeUnit.MILLISECONDS);
        return true;
    }

    /** Ends the loop, but leaves the script able to run again when the plugin is switched back on. */
    public void stopLoop() {
        if (mainScheduledFuture != null) {
            mainScheduledFuture.cancel(true);
        }
    }

    /** A health of 0 is only read while logging in or already dead. */
    static Do next(int health, int full, boolean food) {
        return health <= 0 || health > full / 2 ? Do.NOTHING : food ? Do.EAT : Do.ESCAPE;
    }

    /** The best there is. Bank notes look like the item but can't be eaten. */
    private static Optional<Rs2ItemModel> food() {
        List<Rs2ItemModel> bag = Rs2Inventory.all(i -> !i.isNoted() && i.getName() != null);
        return QuestSupplies.FOOD.stream()
                .flatMap(f -> bag.stream().filter(i -> i.getName().equalsIgnoreCase(f))).findFirst();
    }

    private static void eat(Rs2ItemModel food, int health) {
        log.info("Quest helper: health {}, eating {}", health, food.getName());
        Rs2Inventory.interact(food, "Eat");
        sleepUntil(() -> Rs2Player.getBoostedSkillLevel(Skill.HITPOINTS) > health, 1_800); // one bite at a time
    }

    private static void escape() {
        Microbot.getConfigManager().setConfiguration(QuestHelperConfig.QUEST_HELPER_GROUP, "TurnOn", false);
        Rs2Walker.setTarget(null);
        String tablet = TABLETS.stream().filter(t -> Rs2Inventory.hasItem(t, true)).findFirst().orElse(null);
        if (tablet != null) {
            Rs2Inventory.interact(tablet, "Break");
        }
        Microbot.log("Quest helper stopped: health is low and there is no food"
                + (tablet == null ? " or teleport" : ", so I used a " + tablet), Level.WARN);
    }
}
