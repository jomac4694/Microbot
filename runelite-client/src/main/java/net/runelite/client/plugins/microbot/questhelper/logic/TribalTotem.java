package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.HashMap;
import java.util.Map;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.api.tileobject.models.Rs2TileObjectModel;
import net.runelite.client.plugins.microbot.util.dialogues.Rs2Dialogue;
import net.runelite.client.plugins.microbot.util.widget.Rs2Widget;

import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

/** The lock with four letters, and the trap in the stairs behind it. Quest Helper does the rest. */
public class TribalTotem extends BaseQuest {
    private static final int LOCK = 369;
    private static final String PASSWORD = "KURT";
    private static final int FIRST_LETTER = 42;
    private static final int FIRST_ARROW = 46;
    private static final int ENTER = 55;

    /** Keeps going one way, so that it gets there whichever way an arrow turns. */
    private final Map<Integer, Integer> arrows = new HashMap<>();
    private boolean trapFound;

    @Override
    public boolean executeCustomLogic() {
        if (Rs2Widget.isWidgetVisible(LOCK, FIRST_LETTER)) {
            return turnLock();
        }
        arrows.clear();
        String step = stepText();
        if (!step.contains("disable a trap")) {
            trapFound = false;
            return true;
        }
        if (Rs2Dialogue.isInDialogue()) {
            String text = Rs2Dialogue.getDialogueText();
            trapFound |= text != null && text.contains("trap");
            return true;
        }
        Rs2TileObjectModel stairs = Microbot.getRs2TileObjectCache().query().withId(ObjectID.TOTEMTRAPSTAIRS).nearest(6);
        if (stairs == null) {
            return true;
        }
        stairs.click(trapFound ? "Climb-up" : "Investigate");
        sleepUntil(() -> Rs2Dialogue.isInDialogue() || !stepText().equals(step), 4_000);
        return false;
    }

    private boolean turnLock() {
        for (int i = 0; i < PASSWORD.length(); i++) {
            int slot = i;
            String letter = letter(slot);
            if (letter.isEmpty()) {
                return true;
            }
            if (letter.charAt(0) != PASSWORD.charAt(slot)) {
                int arrow = arrows.computeIfAbsent(slot, s -> arrowFor(s, letter.charAt(0)));
                Rs2Widget.clickWidget(LOCK, arrow);
                sleepUntil(() -> !letter(slot).equals(letter), 1_200);
                return false;
            }
        }
        Rs2Widget.clickWidget(LOCK, ENTER);
        sleepUntil(() -> !Rs2Widget.isWidgetVisible(LOCK, FIRST_LETTER), 2_400);
        return false;
    }

    /** The one Quest Helper points at: every letter has a left and a right arrow. */
    static int arrowFor(int slot, char letter) {
        int back = Math.floorMod(letter - PASSWORD.charAt(slot), 26);
        return FIRST_ARROW + 2 * slot + (back < 26 - back ? 1 : 0);
    }

    private static String letter(int slot) {
        Widget widget = Rs2Widget.getWidget(LOCK, FIRST_LETTER + slot);
        return widget == null || widget.getText() == null ? "" : widget.getText();
    }
}
