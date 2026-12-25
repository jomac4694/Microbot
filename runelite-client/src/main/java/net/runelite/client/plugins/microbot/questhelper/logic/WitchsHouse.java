package net.runelite.client.plugins.microbot.questhelper.logic;

import lombok.extern.slf4j.Slf4j;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldArea;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.ScriptPauseController;
import net.runelite.client.plugins.microbot.api.npc.models.Rs2NpcModel;
import net.runelite.client.plugins.microbot.questhelper.steps.QuestStep;
import net.runelite.client.plugins.microbot.util.combat.Rs2Combat;
import net.runelite.client.plugins.microbot.util.dialogues.Rs2Dialogue;
import net.runelite.client.plugins.microbot.util.grounditem.Rs2GroundItem;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.inventory.Rs2ItemModel;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;
import net.runelite.client.plugins.microbot.util.widget.Rs2Widget;

import static net.runelite.client.plugins.microbot.util.Global.sleep;
import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

/**
 * Witch's House: the steps that take more than one click or need the witch to look the other way.
 */
@Slf4j
public class WitchsHouse extends BaseQuest {
    private static final int MOUSE = 4000;
    private static final int WITCH_Y = 3463;
    private static final int READ_DIARY = 5;
    /** Twice the longest sneak in the test, in milliseconds. */
    private static final long LONGEST_SNEAK = 120_000;
    private static final WorldPoint MOUSE_HOLE = new WorldPoint(2903, 3466, 0);
    private static final WorldArea HOUSE = new WorldArea(2901, 3466, 7, 11, 0);
    private static final WorldArea SHED = new WorldArea(2934, 3459, 4, 8, 0);

    private static final int[] EXPERIMENTS = {NpcID.SHAPESHIFTERGLOB, NpcID.SHAPESHIFTERSPIDER,
            NpcID.SHAPESHIFTERBEAR, NpcID.SHAPESHIFTERWOLF};
    /** The bear and the wolf can't reach this tile. */
    private static final WorldPoint SAFE_SPOT = new WorldPoint(2936, 3459, 0);
    /** Give the next form this long to appear. */
    private static final long NEXT_FORM = 5_000;

    private long lastExperiment;
    private WitchGarden garden;
    /** When and where the witch was last in view, and which way she went (0 until that is known). */
    private int witchTick;
    private int witchX;
    private int heading;

    @Override
    public boolean executeCustomLogic() {
        QuestStep current = getQuestHelperPlugin().getSelectedQuest().getCurrentStep();
        QuestStep step = current == null ? null : current.getActiveStep();
        WorldPoint at = Rs2Player.getWorldLocation();
        if (step == null || step.getText() == null || at == null) {
            return true;
        }
        String text = String.join(" ", step.getText());
        if (text.startsWith("Use the cheese on the mouse hole")) {
            return finishTalking() && feedTheMouse();
        }
        if (text.startsWith("Pick up the witch's diary")) {
            return readTheDiary();
        }
        if (text.startsWith("Enter the witch's house")) {
            lookAtGarden(); // before it matters
            return true;
        }
        if (text.startsWith("Enter the garden and sneak")) {
            return finishTalking() && sneakTo(WitchGarden.FOUNTAIN, at);
        }
        if (text.startsWith("Use the shed key") || text.startsWith("Enter the shed")) {
            return finishTalking() && sneakTo(WitchGarden.SHED_DOOR, at);
        }
        if (text.startsWith("Pick up the ball") || text.startsWith("If an experiment hasn't spawned")) {
            return finishTalking() && takeTheBall();
        }
        if (text.startsWith("Return the ball to the boy")) {
            return leaveWithTheBall(at);
        }
        return true;
    }

    /** False while a message is open: these steps stop at each one, and nothing else clicks it away. */
    private boolean finishTalking() {
        if (Rs2Dialogue.hasContinue()) {
            Rs2Dialogue.clickContinue();
            sleepUntil(() -> !Rs2Dialogue.hasContinue(), 1_200);
            return false;
        }
        return true;
    }

    private boolean feedTheMouse() {
        Rs2NpcModel mouse = mouse();
        if (mouse == null) {
            if (!Rs2Inventory.contains(ItemID.CHEESE)) {
                return true;
            }
            if (Rs2Player.getWorldLocation().distanceTo(MOUSE_HOLE) > 1) {
                Rs2Walker.walkTo(MOUSE_HOLE, 0);
                return false;
            }
            Rs2Inventory.drop(ItemID.CHEESE);
            sleepUntil(() -> mouse() != null || Rs2Dialogue.hasContinue(), 5_000);
            return false;
        }
        int before = Microbot.getVarbitPlayerValue(VarPlayerID.BALLQUEST);
        Rs2Inventory.use(ItemID.MAGNET);
        if (sleepUntil(Rs2Inventory::isItemSelected, 1_000)) {
            mouse.click();
            sleepUntil(() -> Rs2Dialogue.hasContinue() || Microbot.getVarbitPlayerValue(VarPlayerID.BALLQUEST) != before, 4_000);
        }
        return false;
    }

    private static Rs2NpcModel mouse() {
        return Microbot.getRs2NpcCache().query().withId(MOUSE).nearest(10);
    }

    /** The quest moves on once every page has been turned. */
    private boolean readTheDiary() {
        if (Rs2Widget.isWidgetVisible(InterfaceID.Book.UNIVERSE)) {
            for (int page = 0; page < 15 && Rs2Widget.isWidgetVisible(InterfaceID.Book.PAGE_RIGHT_BUTTON)
                    && Microbot.getVarbitPlayerValue(VarPlayerID.BALLQUEST) < READ_DIARY; page++) {
                Rs2Widget.clickWidget(InterfaceID.Book.PAGE_RIGHT_BUTTON);
                sleep(600, 750); // a page turns once every game tick
            }
            Rs2Widget.clickWidget(InterfaceID.Book.CLOSE_BUTTON);
            sleepUntil(() -> !Rs2Widget.isWidgetVisible(InterfaceID.Book.UNIVERSE), 1_200);
            return false;
        }
        if (!finishTalking()) {
            return false;
        }
        if (!Rs2Inventory.contains(ItemID.WITCHES_DIARY)) {
            return true;
        }
        Rs2Inventory.interact(ItemID.WITCHES_DIARY, "Read");
        sleepUntil(() -> Rs2Widget.isWidgetVisible(InterfaceID.Book.UNIVERSE), 2_000);
        return false;
    }

    private boolean takeTheBall() {
        // Reaching for the ball while a form is alive drains health and stats every time.
        Rs2NpcModel experiment = Microbot.getRs2NpcCache().query().withIds(EXPERIMENTS).nearest(15);
        if (experiment != null) {
            lastExperiment = System.currentTimeMillis();
            if (experiment.getId() >= NpcID.SHAPESHIFTERBEAR && !SAFE_SPOT.equals(Rs2Player.getWorldLocation())) {
                Rs2Walker.walkFastCanvas(SAFE_SPOT);
                sleepUntil(() -> SAFE_SPOT.equals(Rs2Player.getWorldLocation()), 3_000);
            } else if (!Rs2Combat.inCombat()) {
                experiment.click("Attack");
                sleepUntil(Rs2Combat::inCombat, 2_000);
            }
            return false;
        }
        if (System.currentTimeMillis() - lastExperiment < NEXT_FORM) {
            return false;
        }
        if (Rs2Inventory.contains(ItemID.BALL) || !Rs2GroundItem.exists(ItemID.BALL, 12)) {
            return true;
        }
        Rs2GroundItem.interact(ItemID.BALL, "Take", 12);
        sleepUntil(() -> Rs2Inventory.contains(ItemID.BALL) || Rs2Dialogue.hasContinue() || Rs2Player.isInCombat(), 4_000);
        return false;
    }

    /** With a teleport there is no need to pass the witch again. */
    private boolean leaveWithTheBall(WorldPoint at) {
        if (!SHED.contains(at) && WitchGarden.indexOf(at) < 0) {
            return true;
        }
        if (Rs2Inventory.contains(ItemID.POH_TABLET_FALADORTELEPORT)) {
            Rs2Inventory.interact(ItemID.POH_TABLET_FALADORTELEPORT, "Break");
            sleepUntil(() -> Rs2Player.getWorldLocation().distanceTo(at) > 30, 6_000);
            return false;
        }
        if (SHED.contains(at)) {
            Rs2Walker.walkTo(WitchGarden.ROUTE.get(WitchGarden.SHED_DOOR), 0);
            return false;
        }
        return sneakTo(WitchGarden.HOUSE_DOOR, at);
    }

    /** True once it is there, so that Quest Helper can do what the step says. */
    private boolean sneakTo(int goal, WorldPoint at) {
        int here = WitchGarden.indexOf(at);
        if (here < 0) {
            if (HOUSE.contains(at)) {
                Rs2Walker.walkTo(WitchGarden.ROUTE.get(1), 0); // out through the back door, behind the first hedge
                return false;
            }
            return true;
        }
        if (here == goal) {
            return true;
        }
        if (Rs2Player.getRunEnergy() < 35) {
            // On foot there is no way past the gaps in time.
            Rs2ItemModel potion = Rs2Inventory.items(i -> i.getName().startsWith("Stamina potion")).findFirst().orElse(null);
            if (potion != null) {
                Rs2Inventory.interact(potion, "Drink");
                sleepUntil(() -> Rs2Player.getRunEnergy() >= 35, 1_800);
            }
        }
        if (!lookAtGarden()) {
            return false;
        }
        // Watch her every tick until it is there. The moment to go can be a single tick long, and Quest Helper's own
        // loop only comes by every second or third one: then it would hide for ever.
        long end = System.currentTimeMillis() + LONGEST_SNEAK;
        while (here >= 0 && here != goal && System.currentTimeMillis() < end && !Thread.currentThread().isInterrupted()
                && !Microbot.pauseAllScripts.get() && !ScriptPauseController.isPaused() && !Rs2Dialogue.isInDialogue()) {
            here = sneakOn(here, goal);
        }
        return false;
    }

    /** One tick of hiding, or one dash. Returns where on the route that ends. */
    private int sneakOn(int here, int goal) {
        lookForWitch();
        int tick = Microbot.getClient().getTickCount();
        if (heading == 0) {
            // The game only shows her within about 15 tiles. Not in view doesn't mean not there.
            Microbot.status = "Waiting for the witch to come into view";
            sleep(100, 150);
            return WitchGarden.indexOf(Rs2Player.getWorldLocation());
        }
        int speed = Rs2Player.getRunEnergy() > 15 ? 2 : 1;
        int now = witchX;
        int way = heading;
        for (int i = witchTick; i < tick; i++) {
            int next = WitchGarden.predict(now, way, 1);
            way = next - now;
            now = next;
        }
        int stop = garden.next(here, goal, new WorldPoint(now, WITCH_Y, 0), way, speed);
        if (stop == here) {
            Microbot.status = "Hiding from the witch";
            sleepUntil(() -> Microbot.getClient().getTickCount() != tick, 700);
        } else {
            run(here, stop, speed);
        }
        return WitchGarden.indexOf(Rs2Player.getWorldLocation());
    }

    /** Works out once what she can see. False while part of the garden isn't loaded. */
    private boolean lookAtGarden() {
        if (garden == null) {
            boolean[][][] seen = Microbot.getClientThread().runOnClientThreadOptional(WitchsHouse::lookFromEverywhere).orElse(null);
            if (seen == null) {
                return false;
            }
            garden = new WitchGarden(seen);
            log.info("Witch's garden, where she sees each tile from: {}", garden.describe());
        }
        return true;
    }

    /** Finishes the dash once started: changing course halfway is what gets one seen. */
    private void run(int here, int stop, int speed) {
        long end = System.currentTimeMillis() + (Math.abs(stop - here) / speed + 4) * 600L;
        while (here != stop && here >= 0 && System.currentTimeMillis() < end) {
            int click = WitchGarden.clickTowards(here, stop);
            Rs2Walker.walkFastCanvas(WitchGarden.ROUTE.get(click));
            int[] last = {here};
            long[] moved = {System.currentTimeMillis()};
            // Click again when it stands still on the way: that is in the open.
            sleepUntil(() -> {
                lookForWitch();
                int i = WitchGarden.indexOf(Rs2Player.getWorldLocation());
                if (i != last[0]) {
                    last[0] = i;
                    moved[0] = System.currentTimeMillis();
                }
                return i < 0 || i == click || System.currentTimeMillis() - moved[0] > 1_300;
            }, 6_000);
            here = WitchGarden.indexOf(Rs2Player.getWorldLocation());
        }
    }

    private void lookForWitch() {
        Rs2NpcModel witch = Microbot.getRs2NpcCache().query().withId(NpcID.NORA_T_HAGG).nearest(60);
        WorldPoint at = witch == null ? null : witch.getWorldLocation();
        if (at == null || at.getX() == witchX) {
            return;
        }
        int tick = Microbot.getClient().getTickCount();
        heading = Math.abs(at.getX() - witchX) <= 3 && tick - witchTick <= 3 ? Integer.signum(at.getX() - witchX) : 0;
        witchX = at.getX();
        witchTick = tick;
    }

    /** What the witch can see from each of her tiles, or null while part of the garden isn't loaded. */
    private static boolean[][][] lookFromEverywhere() {
        WorldView view = Microbot.getClient().getTopLevelWorldView();
        int width = WitchGarden.EAST - WitchGarden.WEST + 1;
        int height = WitchGarden.NORTH - WitchGarden.SOUTH + 1;
        boolean[][][] seen = new boolean[WitchGarden.ROUTE.size()][width][height];
        for (int i = 0; i < seen.length; i++) {
            WorldPoint tile = WitchGarden.ROUTE.get(i);
            if (LocalPoint.fromWorld(view, tile) == null) {
                return null;
            }
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    WorldPoint witch = new WorldPoint(WitchGarden.WEST + x, WitchGarden.SOUTH + y, 0);
                    if (LocalPoint.fromWorld(view, witch) == null) {
                        return null;
                    }
                    seen[i][x][y] = witch.toWorldArea().hasLineOfSightTo(view, tile);
                }
            }
        }
        return seen;
    }
}
