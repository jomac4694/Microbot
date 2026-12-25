package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.api.tileobject.models.Rs2TileObjectModel;
import net.runelite.client.plugins.microbot.questhelper.steps.QuestStep;
import net.runelite.client.plugins.microbot.util.dialogues.Rs2Dialogue;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;

import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

/** Tries the golden key on the monuments in turn: one of the seven, a different one for each player, has the iron key. */
public class PriestInPeril extends BaseQuest {
    private static final WorldPoint MONUMENT_ROOM = new WorldPoint(3423, 9890, 0);
    private static final int ROOM_SIZE = 14;

    private final Set<WorldPoint> tried = new HashSet<>();

    @Override
    public boolean executeCustomLogic() {
        QuestStep current = getQuestHelperPlugin().getSelectedQuest().getCurrentStep();
        QuestStep step = current == null ? null : current.getActiveStep();
        if (step == null || step.getText() == null
                || !isMonumentStep(String.join(" ", step.getText())) || !Rs2Inventory.hasItem(ItemID.PIPKEY_GOLD)) {
            return true;
        }
        if (Rs2Dialogue.hasContinue()) {
            Rs2Dialogue.clickContinue();
            sleepUntil(() -> !Rs2Dialogue.hasContinue(), 1_200);
            return false;
        }
        WorldPoint here = Rs2Player.getWorldLocation();
        if (here.distanceTo(MONUMENT_ROOM) > ROOM_SIZE) {
            Rs2Walker.walkTo(MONUMENT_ROOM, 5);
            return false;
        }
        List<Rs2TileObjectModel> monuments = Microbot.getRs2TileObjectCache().query()
                .where(o -> o.getId() >= ObjectID.PRIESTPERIL_GRAVE_BASE1 && o.getId() <= ObjectID.PRIESTPERIL_GRAVE_BASE7)
                .toList();
        if (monuments.isEmpty()) {
            return true; // Quest Helper then says that the player has to do this
        }
        Optional<Rs2TileObjectModel> next = monuments.stream().filter(m -> !tried.contains(m.getWorldLocation()))
                .min(Comparator.comparingInt(m -> m.getWorldLocation().distanceTo(here)));
        if (next.isEmpty()) {
            tried.clear(); // a click may have missed, so go round again
            return false;
        }
        useKeyOn(next.get());
        return false;
    }

    static boolean isMonumentStep(String text) {
        return text.contains("study the monuments");
    }

    private void useKeyOn(Rs2TileObjectModel monument) {
        WorldPoint at = monument.getWorldLocation();
        if (Rs2Player.getWorldLocation().distanceTo(at) > 3) {
            Rs2Walker.walkTo(at, 2);
            if (Rs2Player.getWorldLocation().distanceTo(at) > 5) {
                return;
            }
        }
        Microbot.status = "Trying the golden key on a monument";
        Rs2Inventory.use(ItemID.PIPKEY_GOLD);
        if (!sleepUntil(Rs2Inventory::isItemSelected, 1_000)) {
            return;
        }
        monument.click();
        sleepUntil(() -> Rs2Inventory.hasItem(ItemID.PIPKEY_IRON) || Rs2Dialogue.isInDialogue(), 3_000);
        tried.add(at);
    }
}
