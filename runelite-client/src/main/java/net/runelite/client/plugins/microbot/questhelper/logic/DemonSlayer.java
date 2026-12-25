package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.List;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.api.npc.models.Rs2NpcModel;
import net.runelite.client.plugins.microbot.util.dialogues.Rs2Dialogue;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;

import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

/**
 * Banishes Delrith once he is weakened. Quest Helper marks the word a moment after the menu opens, and may close the
 * menu before that; it also doesn't know the weakened Delrith, or that he leaves when it takes too long.
 */
@Slf4j
public class DemonSlayer extends BaseQuest {
    private static final int CUTSCENE = 4606;
    private static final int[] ORDER = {VarbitID.DELRITH_INCANTATION_1, VarbitID.DELRITH_INCANTATION_2,
            VarbitID.DELRITH_INCANTATION_3, VarbitID.DELRITH_INCANTATION_4, VarbitID.DELRITH_INCANTATION_5};
    private static final List<String> WORDS = List.of("Carlem", "Aber", "Camerinthum", "Purchai", "Gabindo");
    private static final WorldPoint CIRCLE = new WorldPoint(3227, 3370, 0);
    private static final WorldPoint OUTSIDE = new WorldPoint(3214, 3374, 0);
    private static final long GONE_MS = 5_000;

    private int said;
    private long lastSeen;

    @Override
    public boolean executeCustomLogic() {
        WorldPoint at = Rs2Player.getWorldLocation();
        if (at == null || at.distanceTo(CIRCLE) > 8 || !Rs2Player.IsInInstance()
                || Microbot.getVarbitValue(CUTSCENE) > 0) {
            lastSeen = System.currentTimeMillis();
            return true;
        }
        List<String> options = Rs2Dialogue.getDialogueOptions().stream().map(Widget::getText).collect(Collectors.toList());
        if (isIncantation(options)) {
            say(options);
            return false;
        }
        if (Rs2Dialogue.hasContinue()) {
            String text = Rs2Dialogue.getDialogueText();
            if (startsOver(text)) {
                said = 0;
            }
            Rs2Dialogue.clickContinue();
            sleepUntil(() -> !Rs2Dialogue.hasContinue(), 1_200);
            return false;
        }
        Rs2NpcModel weakened = Microbot.getRs2NpcCache().query().withId(NpcID.DELRITH_WEAKENED).nearest(15);
        if (weakened != null) {
            lastSeen = System.currentTimeMillis();
            // The talk opens by itself; click him only when it was broken off
            if (!sleepUntil(Rs2Dialogue::isInDialogue, 1_800)) {
                said = 0;
                weakened.click();
                sleepUntil(Rs2Dialogue::isInDialogue, 3_000);
            }
            return false;
        }
        said = 0;
        if (Microbot.getRs2NpcCache().query().withId(NpcID.DELRITH).nearest(20) != null) {
            lastSeen = System.currentTimeMillis();
            return true;
        }
        if (System.currentTimeMillis() - lastSeen > GONE_MS) {
            log.info("Delrith is gone: leaving the circle, to come back for him");
            Rs2Walker.walkTo(OUTSIDE, 1);
            return false;
        }
        return true;
    }

    private void say(List<String> options) {
        if (said >= ORDER.length) {
            said = 0;
        }
        String word = word(Microbot.getVarbitValue(ORDER[said]));
        log.info("Word {}: {}", said + 1, word);
        if (word != null && Rs2Dialogue.keyPressForDialogueOption(word)
                && sleepUntil(() -> !Rs2Dialogue.hasDialogueOption(word), 1_800)) {
            said++;
        }
    }

    static String word(int number) {
        return number >= 0 && number < WORDS.size() ? WORDS.get(number) : null;
    }

    static boolean isIncantation(List<String> options) {
        return WORDS.stream().allMatch(word -> options.stream().anyMatch(o -> o != null && o.endsWith(word)));
    }

    /** The first line of the talk, and what follows a wrong word. */
    static boolean startsOver(String text) {
        return text != null && (text.contains("what was that incantation") || text.contains("wrong incantation"));
    }
}
