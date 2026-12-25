package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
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
import net.runelite.client.plugins.microbot.ScriptPauseController;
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
    static final int RANGE = 100;
    static final int WORTH_CHANGING = 60;
    private static final int LONGEST_WAIT_MS = 5_000;
    private static final WorldArea PEN = new WorldArea(2595, 3351, 15, 14, 0);
    private static final int[] SUIT = {ItemID.CATTLEPROD, ItemID.PLAGUE_JACKET, ItemID.PLAGUE_TROUSERS};

    private Herding herding;
    private int sheepIndex = -1;
    private int stuck;
    private WorldPoint landing;
    private WorldPoint lastPlace;
    private Herding.Move lastMoveMade;
    private long lastMove;
    private long lastProd;
    private final Map<Integer, Long> givenUp = new HashMap<>();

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
        // A sheep runs home when the next prod takes too long, so stay on it between Quest Helper's rounds.
        long end = System.currentTimeMillis() + 20_000;
        landing = null;
        while (sheep != null && System.currentTimeMillis() < end && mayGoOn() && prod(sheep)) {
            sheep = sheep(colour);
        }
        return false;
    }

    private static boolean mayGoOn() {
        return !Thread.currentThread().isInterrupted() && !Microbot.pauseAllScripts.get()
                && !ScriptPauseController.isPaused() && !Rs2Dialogue.isInDialogue();
    }

    /** Microbot's map has the gate open, but the way through the pen is shut. */
    static Herding.Ground ground() {
        CollisionMap map = new CollisionMap(SplitFlagMap.fromResources());
        return (x, y, dx, dy) -> !PEN.contains(new WorldPoint(x + dx, y + dy, 0)) && map.canStep(x, y, 0, dx, dy);
    }

    /** The one that is home soonest. A little extra keeps it with the sheep it has begun with. */
    private Rs2NpcModel sheep(int colour) {
        WorldPoint here = Rs2Player.getWorldLocation();
        Rs2NpcModel best = Microbot.getRs2NpcCache().query()
                .where(n -> n.getId() == colour && herding.distanceLeft(n.getWorldLocation()) < Integer.MAX_VALUE)
                .toList().stream()
                .min(Comparator.comparingDouble(n -> {
                    boolean current = n.getIndex() == sheepIndex;
                    WorldPoint at = current && landing != null ? landing : n.getWorldLocation();
                    return herding.costFrom(at) + at.distanceTo(here) / 2.0 + (current ? 0 : WORTH_CHANGING)
                            + (hasGivenUpOn(n.getIndex()) ? 10_000 : 0);
                })).orElse(null);
        if (best != null && best.getIndex() != sheepIndex) {
            sheepIndex = best.getIndex();
            lastMoveMade = null;
            stuck = 0;
            lastProd = System.currentTimeMillis();
        }
        return best;
    }

    /** One move: prod it, or get to the side it has to be prodded from. False to let Quest Helper have a look. */
    private boolean prod(Rs2NpcModel sheep) {
        WorldPoint from = sheep.getWorldLocation();
        WorldPoint here = Rs2Player.getWorldLocation();
        if (landing == null || hasStopped(sheep)) {
            landing = from;
        }
        // At the gate any prod sends it in. Elsewhere a wrong push is better than letting it run home.
        boolean atGate = herding.distanceLeft(from) <= Herding.NEAR;
        if (atGate || System.currentTimeMillis() - lastProd > LONGEST_WAIT_MS && here.distanceTo(from) <= 2 * Herding.PUSH) {
            log.info("Prodding the sheep at {} from {}, {}", from, here, atGate ? "it is at the gate" : "it has waited too long");
            lastProd = System.currentTimeMillis();
            sheep.click("Prod");
            if (!sleepUntil(() -> !from.equals(sheep.getWorldLocation()), 1_800) && !atGate) {
                giveUpOn(sheep, from);
            }
            landing = null;
            return true;
        }
        // Plan from where it will stop, while it is still on its way there.
        WorldPoint next = landing;
        Herding.Move move = herding.decide(from, next, lastMoveMade, here);
        if (move == null && !hasStopped(sheep)) {
            sleepUntil(() -> hasStopped(sheep), 1_800);
            return true;
        }
        if ((move == null || stuck >= 2) && !hasGivenUpOn(sheep.getIndex())) {
            giveUpOn(sheep, from);
            return true;
        }
        if (move == null || stuck >= 2) {
            // Nothing better around. It may still wander off by itself.
            log.info("Sheep at {} has no good push from {}, prodding it anyway", from, here);
            stuck = 0;
            lastProd = System.currentTimeMillis();
            sheep.click("Prod");
            sleepUntil(() -> !from.equals(sheep.getWorldLocation()), 2_400);
            landing = null;
            return true;
        }
        WorldPoint stand = move.stand;
        int dx = move.dx;
        int dy = move.dy;
        if (!move.prod) {
            if (stand.distanceTo(here) > 12) {
                Rs2Walker.walkTo(stand, 1);
                return false;
            }
            if (!stand.equals(here)) {
                Rs2Walker.walkFastCanvas(stand);
            }
            sleepUntil(() -> herding.isBehind(Rs2Player.getWorldLocation(), sheep.getWorldLocation(), dx, dy)
                    || hasStopped(sheep) && !next.equals(sheep.getWorldLocation()), 600 * (stand.distanceTo(here) / 2 + 2));
            return true;
        }
        if (!sheep.click("Prod")) {
            stuck++;
            return true;
        }
        // Coming straight from behind, the click itself brings the player there, even while the sheep walks on.
        WorldPoint[] at = {from, from};
        boolean prodded = sleepUntil(() -> {
            WorldPoint now = sheep.getWorldLocation();
            boolean moved = !now.equals(at[0]);
            at[1] = at[0]; // the four tiles count from where it was prodded
            at[0] = now;
            return moved && now.distanceTo(Rs2Player.getWorldLocation()) <= 2;
        }, 600 * (from.distanceTo(here) / 2 + 3));
        if (!prodded) {
            stuck++;
            return true;
        }
        stuck = 0;
        lastProd = System.currentTimeMillis();
        lastMoveMade = move;
        landing = herding.landing(at[1], dx, dy);
        log.info("Prodded the sheep from {}: {} towards {}, {} left", here, from, landing, herding.distanceLeft(landing));
        return true;
    }

    /** The quest needs only one sheep of each colour, so another one will do. */
    private void giveUpOn(Rs2NpcModel sheep, WorldPoint at) {
        log.info("The sheep at {} won't move, trying another one", at);
        givenUp.put(sheep.getIndex(), System.currentTimeMillis() + 60_000);
        stuck = 0;
        landing = null;
    }

    private boolean hasGivenUpOn(int index) {
        return givenUp.getOrDefault(index, 0L) > System.currentTimeMillis();
    }

    /** By its place, not by how it looks: standing still for two game ticks. */
    private boolean hasStopped(Rs2NpcModel sheep) {
        WorldPoint now = sheep.getWorldLocation();
        if (!now.equals(lastPlace)) {
            lastPlace = now;
            lastMove = System.currentTimeMillis();
        }
        return System.currentTimeMillis() - lastMove > 1_200;
    }

    static int colourOf(String step) {
        String[] names = {"red", "green", "blue", "yellow"};
        int[] ids = {NpcID.HERDER_PLAGUESHEEP_1, NpcID.HERDER_PLAGUESHEEP_2, NpcID.HERDER_PLAGUESHEEP_3, NpcID.HERDER_PLAGUESHEEP_4};
        return IntStream.range(0, 4).filter(i -> step.startsWith("Prod one of the " + names[i] + " sheep")).map(i -> ids[i])
                .findFirst().orElse(-1);
    }
}
