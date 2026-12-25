package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.List;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.util.dialogues.Rs2Dialogue;
import net.runelite.client.plugins.microbot.util.equipment.Rs2Equipment;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.security.Login;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;

import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

/** Looks for Bob, waits for the potatoes, and puts the weapon away for the doctor's visit. Quest Helper does the rest. */
@Slf4j
public class TailOfTwoCats extends BaseQuest {
    /** Where Bob often gets stuck, says the wiki. He is somewhere else in every world. */
    static final List<WorldPoint> HAUNTS = List.of(
            new WorldPoint(3188, 3424, 0), new WorldPoint(3105, 3383, 0), new WorldPoint(2819, 3442, 0));
    static final int WORLDS_EACH = 8;
    /** The game logs out who does nothing for five minutes. */
    private static final long STRETCH_MS = 150_000;
    private static final WorldPoint GARDEN = new WorldPoint(2919, 3560, 0);

    private int hops;
    private long stretched;

    @Override
    public boolean executeCustomLogic() {
        WorldPoint at = Rs2Player.getWorldLocation();
        if (at == null || Rs2Dialogue.isInDialogue()) {
            return true;
        }
        String step = stepText();
        if (step.contains("locate Bob")) {
            return lookForBob(at);
        }
        hops = 0;
        if (step.contains("potatoes to grow")) {
            Microbot.status = "Waiting for the potatoes to grow";
            if (System.currentTimeMillis() - stretched > STRETCH_MS) {
                stretched = System.currentTimeMillis();
                Rs2Walker.walkTo(at.equals(GARDEN) ? GARDEN.dx(-1) : GARDEN, 0);
            }
            return false;
        }
        if (step.contains("no weapon/shield")) {
            for (EquipmentInventorySlot slot : List.of(EquipmentInventorySlot.WEAPON, EquipmentInventorySlot.SHIELD)) {
                if (Rs2Equipment.isWearing(slot)) {
                    Rs2Equipment.unEquip(slot);
                    sleepUntil(() -> !Rs2Equipment.isWearing(slot), 1_800);
                    return false;
                }
            }
        }
        return true;
    }

    /** Quest Helper goes on by itself once he is in view. */
    private boolean lookForBob(WorldPoint at) {
        WorldPoint haunt = haunt(hops);
        if (at.distanceTo(haunt) > 4) {
            Rs2Walker.walkTo(haunt, 3);
            return false;
        }
        int world = Login.getRandomWorld(true);
        log.info("No Bob at {}, trying world {}", haunt, world);
        Microbot.status = "Looking for Bob in world " + world;
        if (Microbot.hopToWorld(world)) {
            hops++;
            sleepUntil(() -> !stepText().contains("locate Bob"), 2_400); // everyone takes a moment to appear
        }
        return false;
    }

    static WorldPoint haunt(int hops) {
        return HAUNTS.get(hops / WORLDS_EACH % HAUNTS.size());
    }
}
