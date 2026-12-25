package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldArea;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.api.tileobject.models.Rs2TileObjectModel;
import net.runelite.client.plugins.microbot.questhelper.steps.QuestStep;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.plugins.microbot.util.dialogues.Rs2Dialogue;
import net.runelite.client.plugins.microbot.util.equipment.Rs2Equipment;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.inventory.Rs2ItemModel;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;
import org.slf4j.event.Level;

import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

/**
 * Waterfall Quest: Glarial's tomb lets nobody in with weapons, armour or runes, and the last room needs
 * a rune of each kind on each of its six pillars.
 */
public class WaterfallQuest extends BaseQuest {
    private static final int PILLARS = 6;
    private static final int[] RUNES = {ItemID.AIRRUNE, ItemID.WATERRUNE, ItemID.EARTHRUNE};
    /** Using the amulet too early does up to 20 damage. */
    private static final int WORST_HIT = 20;
    private static final Pattern ALLOWED_IN_TOMB = Pattern.compile(
            "glarial|^coins$|potion|necklace|amulet|ring of|bracelet|trout|salmon|tuna|lobster|swordfish|monkfish|shark"
                    + "|^bread$|^cooked (chicken|meat)$|^shrimps$", Pattern.CASE_INSENSITIVE);

    private static final WorldArea PILLAR_ROOM = new WorldArea(2561, 9902, 10, 16, 0);

    /** Pillar and rune together, like "2562,9910:556". */
    private final Set<String> placed = new HashSet<>();
    private final Set<String> refused = new HashSet<>();
    private int sure;

    @Override
    public boolean executeCustomLogic() {
        QuestStep current = getQuestHelperPlugin().getSelectedQuest().getCurrentStep();
        QuestStep step = current == null ? null : current.getActiveStep();
        if (step == null || step.getText() == null) {
            return true;
        }
        String text = String.join(" ", step.getText());
        if (text.startsWith("Bank everything besides the pebble")) {
            return leaveGearBehind();
        }
        if (text.startsWith("Use 1 earth, water and air rune")) {
            return useRunesAndAmulet();
        }
        return true;
    }

    /** The room with the chalice, 38 tiles further east, looks the same and is loaded at the same time. */
    static boolean isInPillarRoom(WorldPoint point) {
        return point != null && PILLAR_ROOM.contains(point);
    }

    static boolean isAllowedInTomb(String name) {
        return name != null && ALLOWED_IN_TOMB.matcher(name).find();
    }

    /** True when nothing on the player keeps the tomb shut. */
    private boolean leaveGearBehind() {
        List<Integer> worn = Rs2Equipment.all().filter(i -> !isAllowedInTomb(i.getName()))
                .map(Rs2ItemModel::getId).collect(Collectors.toList());
        if (worn.isEmpty() && Rs2Inventory.items().allMatch(i -> isAllowedInTomb(i.getName()))) {
            if (Rs2Bank.isOpen()) {
                Rs2Bank.closeBank();
            }
            return true;
        }
        Microbot.status = "Banking what Glarial's tomb doesn't allow";
        if (!worn.isEmpty() && !Rs2Inventory.isFull()) {
            // Taking something off closes the bank, so do it all first
            if (Rs2Bank.isOpen()) {
                Rs2Bank.closeBank();
            }
            int id = worn.get(0);
            Rs2Equipment.unEquip(id);
            sleepUntil(() -> !Rs2Equipment.isWearing(id), 2_000);
            return false;
        }
        if (!Rs2Bank.isOpen()) {
            Rs2Bank.walkToBankAndUseBank();
            sleepUntil(Rs2Bank::isOpen, 5_000);
            return false;
        }
        Rs2Bank.depositAllExcept((Rs2ItemModel i) -> isAllowedInTomb(i.getName()));
        sleepUntil(() -> Rs2Inventory.items().allMatch(i -> isAllowedInTomb(i.getName())), 3_000);
        return false;
    }

    private boolean useRunesAndAmulet() {
        if (Rs2Dialogue.hasContinue()) {
            Rs2Dialogue.clickContinue();
            sleepUntil(() -> !Rs2Dialogue.hasContinue(), 1_200);
            return false;
        }
        List<Rs2TileObjectModel> pillars = Microbot.getRs2TileObjectCache().query()
                .withId(ObjectID.STONEPILLAR_SMALL_WATERFALL_QUEST)
                .where(p -> isInPillarRoom(p.getWorldLocation())).toList();
        if (pillars.size() != PILLARS) {
            Microbot.log("Quest helper: expected " + PILLARS + " pillars here but see " + pillars.size(), Level.WARN);
            return true;
        }
        WorldPoint here = Rs2Player.getWorldLocation();
        pillars.sort(java.util.Comparator.comparingInt(p -> p.getWorldLocation().distanceTo(here)));
        for (Rs2TileObjectModel pillar : pillars) {
            for (int rune : RUNES) {
                String key = pillar.getWorldLocation().getX() + "," + pillar.getWorldLocation().getY() + ":" + rune;
                if (!placed.contains(key)) {
                    place(key, pillar, rune);
                    return false;
                }
            }
        }
        return useAmulet();
    }

    private void place(String key, Rs2TileObjectModel pillar, int rune) {
        int before = Rs2Inventory.itemQuantity(rune);
        if (before == 0) {
            // They were all used on an earlier visit, or there are too few and the amulet would hurt.
            placed.add(key);
            return;
        }
        Rs2Inventory.use(rune);
        if (!sleepUntil(Rs2Inventory::isItemSelected, 1_000)) {
            return;
        }
        pillar.click();
        if (sleepUntil(() -> Rs2Inventory.itemQuantity(rune) < before, 6_000)) {
            placed.add(key);
            sure++;
        } else if (!refused.add(key)) {
            placed.add(key); // refused twice: this pillar already has one
        }
    }

    private boolean useAmulet() {
        if (sure < PILLARS * RUNES.length && Rs2Player.getBoostedSkillLevel(Skill.HITPOINTS) <= WORST_HIT) {
            Microbot.log("Quest helper: paused, I can't tell whether every pillar has its runes, and using the amulet"
                    + " too early could kill at this health", Level.WARN);
            return false;
        }
        int amulet = ItemID.GLARIALS_AMULET_WATERFALL_QUEST;
        if (Rs2Equipment.isWearing(amulet)) {
            Rs2Equipment.unEquip(amulet);
            sleepUntil(() -> Rs2Inventory.contains(amulet), 2_000);
            return false;
        }
        WorldPoint before = Rs2Player.getWorldLocation();
        Rs2Inventory.use(amulet);
        if (sleepUntil(Rs2Inventory::isItemSelected, 1_000)) {
            Microbot.getRs2TileObjectCache().query().withId(ObjectID.STATUE_QUEEN_WATERFALL_QUEST)
                    .where(s -> isInPillarRoom(s.getWorldLocation())).interact();
            sleepUntil(() -> Rs2Dialogue.hasContinue() || Rs2Player.getWorldLocation().distanceTo(before) > 20, 8_000);
        }
        return false;
    }
}
