package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.LinkedHashMap;
import java.util.Map;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.api.tileitem.models.Rs2TileItemModel;
import net.runelite.client.plugins.microbot.api.tileobject.models.Rs2TileObjectModel;
import net.runelite.client.plugins.microbot.util.dialogues.Rs2Dialogue;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;

import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

/** Picks up the five coloured balls in the castle and puts each on its place. Quest Helper does the rest. */
public class DeathPlateau extends BaseQuest {
    private static final int ROOM = 14;
    static final Map<Integer, WorldPoint> BALLS = new LinkedHashMap<>();

    static {
        BALLS.put(ItemID.DEATH_CANNONBALL_RED, new WorldPoint(2894, 3563, 0));
        BALLS.put(ItemID.DEATH_CANNONBALL_BLUE, new WorldPoint(2894, 3562, 0));
        BALLS.put(ItemID.DEATH_CANNONBALL_YELLOW, new WorldPoint(2895, 3562, 0));
        BALLS.put(ItemID.DEATH_CANNONBALL_PURPLE, new WorldPoint(2895, 3563, 0));
        BALLS.put(ItemID.DEATH_CANNONBALL_GREEN, new WorldPoint(2895, 3564, 0));
    }

    @Override
    public boolean executeCustomLogic() {
        if (!isBallStep(stepText()) || Rs2Dialogue.isInDialogue()) {
            return true;
        }
        for (Map.Entry<Integer, WorldPoint> ball : BALLS.entrySet()) {
            int id = ball.getKey();
            WorldPoint place = ball.getValue();
            if (Rs2Inventory.hasItem(id)) {
                put(id, place);
                return false;
            }
            Rs2TileItemModel lying = Microbot.getRs2TileItemCache().query().withId(id).nearest(ROOM);
            if (lying == null) {
                return true; // not in the castle yet: Quest Helper walks there
            }
            if (!place.equals(lying.getWorldLocation())) {
                lying.click("Take");
                sleepUntil(() -> Rs2Inventory.hasItem(id), 5_000);
                return false;
            }
        }
        return true;
    }

    static boolean isBallStep(String step) {
        return step.contains("mechanism");
    }

    private static void put(int ball, WorldPoint place) {
        Rs2TileObjectModel spot = Microbot.getRs2TileObjectCache().query()
                .withIds(ObjectID.DEATH_STONE_MECHANISM_SIDE, ObjectID.DEATH_STONE_MECHANISM_CORNER)
                .where(o -> place.equals(o.getWorldLocation())).nearest(ROOM);
        Rs2Inventory.use(ball);
        if (spot != null && sleepUntil(Rs2Inventory::isItemSelected, 1_000)) {
            spot.click();
            sleepUntil(() -> !Rs2Inventory.hasItem(ball), 5_000);
        }
    }
}
