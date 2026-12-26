package net.runelite.client.plugins.microbot.supplies;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.questhelper.questhelpers.QuestHelper;
import net.runelite.client.plugins.microbot.questhelper.questinfo.QuestHelperQuest;
import net.runelite.client.plugins.microbot.questhelper.requirements.item.ItemRequirement;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;

/** One trip for supplies at a time, in the background. Whoever asked for it looks at {@link #state()} and {@link #said()}. */
@Slf4j
public final class SuppliesRun {
    public enum State { NONE, RUNNING, DONE, NOTHING, FAILED }

    private static State state = State.NONE;
    private static final List<String> said = new ArrayList<>();
    private static volatile boolean stopped;
    private static Thread thread;

    private SuppliesRun() {
    }

    public static synchronized State state() {
        return state;
    }

    public static synchronized boolean isRunning() {
        return state == State.RUNNING;
    }

    public static synchronized List<String> said() {
        return new ArrayList<>(said);
    }

    private static synchronized void say(String what) {
        said.add(what);
        log.info("Supplies: {}", what);
    }

    private static synchronized void end(State with) {
        state = with;
    }

    /** False when a trip is still under way. */
    private static synchronized boolean start(Function<GameSupplies, Boolean> trip) {
        if (state == State.RUNNING) {
            return false;
        }
        state = State.RUNNING;
        stopped = false;
        said.clear();
        thread = new Thread(() -> {
            try {
                end(trip.apply(new GameSupplies(() -> stopped, SuppliesRun::say)) ? State.DONE : State.NOTHING);
            } catch (Supplies.Failed e) {
                say(e.getMessage());
                end(State.FAILED);
            } catch (Exception e) {
                log.warn("Supplies failed", e);
                say("went wrong: " + e);
                end(State.FAILED);
            }
        }, "Supplies");
        thread.setDaemon(true);
        thread.start();
        return true;
    }

    /** Also calls off its walk. */
    public static synchronized boolean stop() {
        if (state != State.RUNNING) {
            return false;
        }
        stopped = true;
        thread.interrupt();
        Rs2Walker.setTarget(null);
        return true;
    }

    public static boolean get(Map<String, Integer> items, boolean carry, Integer limit) {
        return start(game -> {
            new Supplies(game, limit).get(items, carry);
            return true;
        });
    }

    public static boolean quest(String name, boolean started, Integer limit) {
        return start(game -> {
            new Supplies(game, limit).prepare(name, recommended(name), started);
            return true;
        });
    }

    public static boolean kitten(boolean buy) {
        return start(game -> new Kitten(game).fetch(buy));
    }

    public static boolean bankCat() {
        return start(game -> new Kitten(game).bankCat());
    }

    private static List<String> recommended(String name) {
        QuestHelper quest = null;
        for (QuestHelperQuest q : QuestHelperQuest.values()) {
            if (q.getName().equalsIgnoreCase(name)) {
                quest = q.getQuestHelper();
            }
        }
        if (quest == null) {
            throw new Supplies.Failed("Quest Helper has no quest called " + name);
        }
        QuestHelper helper = quest;
        return Microbot.getClientThread().runOnClientThreadOptional(() -> {
            helper.initializeRequirements();
            List<String> out = new ArrayList<>();
            List<ItemRequirement> items = helper.getItemRecommended();
            if (items != null) {
                for (ItemRequirement i : items) {
                    if (i != null && i.getName() != null) {
                        out.add(i.getQuantity() > 1 ? i.getQuantity() + " x " + i.getName() : i.getName());
                    }
                }
            }
            return out;
        }).orElse(List.of());
    }
}
