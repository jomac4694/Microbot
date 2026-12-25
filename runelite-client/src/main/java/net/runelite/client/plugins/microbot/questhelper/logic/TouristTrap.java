package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.function.Predicate;
import net.runelite.client.plugins.microbot.questhelper.steps.QuestStep;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.plugins.microbot.util.equipment.Rs2Equipment;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.inventory.Rs2ItemModel;

import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

/**
 * The Tourist Trap: guards jail anyone who enters the mining camp with gear on, or leaves it dressed as a slave.
 * Quest Helper only says so in its text. Desert clothes make the water last longer.
 */
public class TouristTrap extends BaseQuest {
    @Override
    public boolean executeCustomLogic() {
        QuestStep current = getQuestHelperPlugin().getSelectedQuest().getCurrentStep();
        QuestStep step = current == null ? null : current.getActiveStep();
        if (step == null || step.getText() == null || Rs2Bank.isOpen()) {
            return true;
        }
        Predicate<String> takeOff = notAllowed(String.join(" ", step.getText()));
        if (takeOff != null) {
            Rs2ItemModel worn = Rs2Equipment.all().filter(i -> takeOff.test(i.getName())).findFirst().orElse(null);
            if (worn == null || Rs2Inventory.isFull()) {
                return true;
            }
            Rs2Equipment.unEquip(worn.getId());
            sleepUntil(() -> !Rs2Equipment.isWearing(worn.getId()), 2_000);
            return false;
        }
        if (isInTheDesert(String.join(" ", step.getText()))) {
            Rs2ItemModel robe = Rs2Inventory.items().filter(i -> isDesertClothing(i.getName())).findFirst().orElse(null);
            if (robe != null) {
                Rs2Inventory.wear(robe.getId());
                sleepUntil(() -> Rs2Equipment.isWearing(robe.getId()), 2_000);
                return false;
            }
        }
        return true;
    }

    /** What has to come off for this step, or null when it doesn't matter. */
    static Predicate<String> notAllowed(String step) {
        if (step.startsWith("UNEQUIP ALL COMBAT GEAR") || step.startsWith("Talk to the Male Slave")) {
            return name -> !isDesertClothing(name);
        }
        if (step.startsWith("UNEQUIP THE SLAVE CLOTHES")) {
            return name -> name != null && name.startsWith("Slave ");
        }
        return null;
    }

    /** The steps before the first visit to the camp. After that the slave has the clothes. */
    static boolean isInTheDesert(String step) {
        return step.startsWith("Talk to Irena south of the Shantay Pass.") || step.contains("Mercenary Captain");
    }

    static boolean isDesertClothing(String name) {
        return "Desert shirt".equals(name) || "Desert robe".equals(name) || "Desert boots".equals(name);
    }
}
