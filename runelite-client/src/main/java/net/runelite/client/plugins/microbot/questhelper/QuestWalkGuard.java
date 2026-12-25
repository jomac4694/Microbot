package net.runelite.client.plugins.microbot.questhelper;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.Script;
import net.runelite.client.plugins.microbot.questhelper.steps.QuestStep;
import net.runelite.client.plugins.microbot.util.dialogues.Rs2Dialogue;
import net.runelite.client.plugins.microbot.util.walker.Rs2ActiveRouteStatus;
import net.runelite.client.plugins.microbot.util.walker.Rs2PathApi;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;

/**
 * Drops Quest Helper's walk when the quest has moved on to another step, or when a short route turned into a trip
 * across the map because a door on it would not open. {@link QuestScript} is busy until its walk ends, so without
 * this it kept walking to a slave from inside a cell, and teleported away to get there. Also when a scene starts: each
 * click cut off Denath's speech and led out of the stone circle, which started the scene over again. And when a
 * question is waiting for the quest's own answer.
 */
@Slf4j
public class QuestWalkGuard extends Script {
    private static final int CUTSCENE = 4606;

    private final Map<Set<WorldPoint>, Integer> shortest = new HashMap<>();
    private Object step;

    public boolean run(QuestHelperConfig config, QuestHelperPlugin plugin) {
        mainScheduledFuture = scheduledExecutorService.scheduleWithFixedDelay(() -> {
            try {
                if (!Microbot.isLoggedIn() || !config.startStopQuestHelper()) {
                    forget();
                    return;
                }
                QuestStep now = QuestScript.activeStep(plugin.getSelectedQuest());
                Rs2ActiveRouteStatus route = Rs2PathApi.getActiveRouteStatus();
                String reason = route.isPresent() && isAsked() ? "question" : reasonToDrop(now, Microbot.getVarbitValue(CUTSCENE) > 0, route.isPresent(), route.getTargets(),
                        route.isReady() ? route.getRawPath().size() : 0);
                if (reason != null) {
                    log.info("Dropping the walk to {}: {}", route.getTargets(), reason);
                    Rs2Walker.clearWalkingRoute("quest-helper:" + reason);
                }
            } catch (Exception ex) {
                log.warn("Quest walk check failed", ex);
            }
        }, 0, 150, TimeUnit.MILLISECONDS);
        return true;
    }

    /** Is there a question with an answer that Quest Helper marked? It can't give that while it walks. */
    private static boolean isAsked() {
        return Rs2Dialogue.getDialogueOptions().stream()
                .anyMatch(option -> option.getText() != null && option.getText().startsWith("["));
    }

    /** Ends the loop, but leaves the guard able to run again when the plugin is switched back on. */
    public void stopLoop() {
        if (mainScheduledFuture != null) {
            mainScheduledFuture.cancel(true);
        }
        forget();
    }

    private void forget() {
        shortest.clear();
        step = null;
    }

    /** @param tiles length of the route, or 0 while it is not known */
    String reasonToDrop(Object now, boolean cutscene, boolean walking, Set<WorldPoint> targets, int tiles) {
        if (now != step) {
            boolean movedOn = step != null && now != null;
            shortest.clear();
            step = now;
            if (movedOn && walking) {
                return "step-changed";
            }
        }
        if (walking && cutscene) {
            return "cutscene";
        }
        if (!walking || tiles <= 0) {
            return null;
        }
        int least = shortest.merge(targets, tiles, Math::min);
        return tiles > 5 * least + 100 ? "route-grew" : null;
    }
}
