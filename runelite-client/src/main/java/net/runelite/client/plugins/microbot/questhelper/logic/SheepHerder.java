package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.Comparator;
import java.util.stream.IntStream;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.coords.WorldArea;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.api.npc.models.Rs2NpcModel;
import net.runelite.client.plugins.microbot.questhelper.steps.QuestStep;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.CollisionMap;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.SplitFlagMap;
import net.runelite.client.plugins.microbot.util.dialogues.Rs2Dialogue;
import net.runelite.client.plugins.microbot.util.equipment.Rs2Equipment;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;

import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

/** Sheep Herder: Quest Helper says which sheep to prod, but not from which side. */
@Slf4j
public class SheepHerder extends BaseQuest {
    static final WorldPoint GATE = new WorldPoint(2594, 3362, 0);
    static final int RANGE = 160;
    private static final WorldArea PEN = new WorldArea(2595, 3351, 15, 14, 0);
    private static final int[] SUIT = {ItemID.CATTLEPROD, ItemID.PLAGUE_JACKET, ItemID.PLAGUE_TROUSERS};

    private Herding herding;
    private int sheepIndex = -1;
    private int stuck;

    @Override
    public boolean executeCustomLogic() {
        QuestStep current = getQuestHelperPlugin().getSelectedQuest().getCurrentStep();
        QuestStep step = current == null ? null : current.getActiveStep();
        int colour = step == null || step.getText() == null ? -1 : colourOf(String.join(" ", step.getText()));
        if (colour < 0 || Rs2Dialogue.isInDialogue()) {
            return true;
        }
        for (int id : SUIT) {
            if (!Rs2Equipment.isWearing(id)) {
                if (!Rs2Inventory.hasItem(id)) {
                    return true;
                }
                Rs2Inventory.wear(id);
                sleepUntil(() -> Rs2Equipment.isWearing(id), 2_000);
                return false;
            }
        }
        if (herding == null) {
            herding = new Herding(ground(), GATE, RANGE);
        }
        Rs2NpcModel sheep = sheep(colour);
        if (sheep == null) {
            return true; // too far away to see: Quest Helper walks there
        }
        Rs2Walker.clearWalkingRoute("quest-helper:herding");
        prod(sheep);
        return false;
    }

    /** Microbot's map has the gate open, but the way through the pen is shut. */
    static Herding.Ground ground() {
        CollisionMap map = new CollisionMap(SplitFlagMap.fromResources());
        return (x, y, dx, dy) -> !PEN.contains(new WorldPoint(x + dx, y + dy, 0)) && map.canStep(x, y, 0, dx, dy);
    }

    /** Stays with the sheep it has begun with, since the others of its colour are still far away. */
    private Rs2NpcModel sheep(int colour) {
        WorldPoint here = Rs2Player.getWorldLocation();
        Rs2NpcModel best = Microbot.getRs2NpcCache().query()
                .where(n -> n.getId() == colour && herding.distanceLeft(n.getWorldLocation()) < Integer.MAX_VALUE)
                .toList().stream()
                .min(Comparator.comparingInt(n -> (n.getIndex() == sheepIndex ? 0 : 1_000)
                        + herding.distanceLeft(n.getWorldLocation()) + n.getWorldLocation().distanceTo(here))).orElse(null);
        if (best != null && best.getIndex() != sheepIndex) {
            sheepIndex = best.getIndex();
            stuck = 0;
        }
        return best;
    }

    private void prod(Rs2NpcModel sheep) {
        WorldPoint from = sheep.getWorldLocation();
        WorldPoint here = Rs2Player.getWorldLocation();
        WorldPoint stand = herding.distanceLeft(from) <= Herding.NEAR
                ? herding.standForLastPush(from, 1) : herding.standFor(from, here);
        if (stand == null || stuck >= 3) {
            // Any prod moves it, and from its new place there may be a way.
            log.info("Sheep at {} has no good push from {}, prodding it anyway", from, here);
            stuck = 0;
        } else if (!stand.equals(here)) {
            if (stand.distanceTo(here) > 12) {
                Rs2Walker.walkTo(stand, 1);
                return;
            }
            Rs2Walker.walkFastCanvas(stand);
            // The sheep wanders, so look again as soon as it has moved.
            sleepUntil(() -> stand.equals(Rs2Player.getWorldLocation()) || !from.equals(sheep.getWorldLocation()),
                    600 * (stand.distanceTo(here) + 3));
            return;
        }
        if (!sheep.click("Prod")) {
            stuck++;
            return;
        }
        if (!sleepUntil(() -> !from.equals(sheep.getWorldLocation()), 2_400)) {
            stuck++;
            return;
        }
        sleepUntil(() -> !sheep.isMoving(), 3_600);
        log.info("Prodded the sheep from {}: {} to {}, {} left", stand, from, sheep.getWorldLocation(),
                herding.distanceLeft(sheep.getWorldLocation()));
    }

    static int colourOf(String step) {
        String[] names = {"red", "green", "blue", "yellow"};
        int[] ids = {NpcID.HERDER_PLAGUESHEEP_1, NpcID.HERDER_PLAGUESHEEP_2, NpcID.HERDER_PLAGUESHEEP_3, NpcID.HERDER_PLAGUESHEEP_4};
        return IntStream.range(0, 4).filter(i -> step.startsWith("Prod one of the " + names[i] + " sheep")).map(i -> ids[i])
                .findFirst().orElse(-1);
    }
}
