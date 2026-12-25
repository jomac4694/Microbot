package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.function.Predicate;
import net.runelite.api.gameval.ObjectID;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.questhelper.steps.QuestStep;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.plugins.microbot.util.dialogues.Rs2Dialogue;
import net.runelite.client.plugins.microbot.util.equipment.Rs2Equipment;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.inventory.Rs2ItemModel;

import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

/**
 * The Tourist Trap: guards jail anyone who enters the mining camp with gear on, or leaves it dressed as a slave.
 * Quest Helper only says so in its text. Desert clothes make the water last longer.
 */
public class TouristTrap extends BaseQuest {
    private static final String PICK_THE_LOCK = "let's give it a go";
    private static final int GUARD_NEARBY = 4;
    private static final long LONGEST_WAIT_MS = 15_000;

    private static final long TALK_OVER_MS = 3_000; // the driver pauses between lines

    private long waitingSince;
    private long lastTalk;
    private boolean searchCart = true;
    private boolean cartTalk;

    @Override
    public boolean executeCustomLogic() {
        QuestStep current = getQuestHelperPlugin().getSelectedQuest().getCurrentStep();
        QuestStep step = current == null ? null : current.getActiveStep();
        if (step == null || step.getText() == null || Rs2Bank.isOpen()) {
            return true;
        }
        if (Rs2Dialogue.hasDialogueOption(PICK_THE_LOCK, false)) {
            // A guard who sees the slave's chains being picked puts the player in a cell
            boolean guard = !Microbot.getRs2NpcCache().query().withName("Guard").within(GUARD_NEARBY).toList().isEmpty();
            long now = System.currentTimeMillis();
            waitingSince = waitingSince == 0 ? now : waitingSince;
            if (mustWait(guard, now - waitingSince)) {
                return false;
            }
        }
        waitingSince = 0;
        if (String.join(" ", step.getText()).startsWith("Talk to the Mine Cart Driver") && !leaveOnTheCart()) {
            return false;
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
        if (String.join(" ", step.getText()).contains("Mercenary Captain")) {
            Rs2ItemModel staff = Rs2Inventory.items().filter(i -> isStaff(i.getName())).findFirst().orElse(null);
            if (staff != null) { // it came off at the gate, and is needed again when the key was lost
                Rs2Inventory.wear(staff.getId());
                sleepUntil(() -> Rs2Equipment.isWearing(staff.getId()), 2_000);
                return false;
            }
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

    /**
     * Once the driver agrees he only says he is busy, and the player has to search his cart. Searching it too early
     * does no harm, so do that after every talk. False while Quest Helper should not talk to him.
     */
    private boolean leaveOnTheCart() {
        long now = System.currentTimeMillis();
        if (Rs2Dialogue.isInDialogue()) {
            lastTalk = now;
            searchCart |= !cartTalk;
            return true;
        }
        if (now - lastTalk < TALK_OVER_MS) {
            return false;
        }
        cartTalk = searchCart;
        if (!searchCart) {
            return true;
        }
        searchCart = false;
        Microbot.getRs2TileObjectCache().query().fromWorldView()
                .withId(ObjectID.TOURTRAP_QIP_MULTI_FLATBACK_CART).interact("Search", 10);
        sleepUntil(Rs2Dialogue::isInDialogue, 5_000);
        return false;
    }

    static boolean mustWait(boolean guardNearby, long waitedMs) {
        return guardNearby && waitedMs < LONGEST_WAIT_MS;
    }

    /** What has to come off for this step, or null when it doesn't matter. */
    static Predicate<String> notAllowed(String step) {
        if (step.startsWith("UNEQUIP ALL COMBAT GEAR") || step.startsWith("Talk to the Male Slave")) {
            return name -> !isDesertClothing(name);
        }
        if (step.startsWith("UNEQUIP THE SLAVE CLOTHES")) {
            return name -> name != null && name.startsWith("Slave ");
        }
        // No fights after the captain, and in the camp and the mine a weapon in hand means jail
        return isInTheDesert(step) ? null : name -> !isDesertClothing(name) && (name == null || !name.startsWith("Slave "));
    }

    /** The steps before the first visit to the camp. After that the slave has the clothes. */
    static boolean isInTheDesert(String step) {
        return step.startsWith("Talk to Irena south of the Shantay Pass.") || step.contains("Mercenary Captain");
    }

    static boolean isStaff(String name) {
        return name != null && name.startsWith("Staff of ");
    }

    static boolean isDesertClothing(String name) {
        return "Desert shirt".equals(name) || "Desert robe".equals(name) || "Desert boots".equals(name);
    }
}
