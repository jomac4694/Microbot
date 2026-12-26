package net.runelite.client.plugins.microbot.catcare;

import java.util.Map;
import net.runelite.client.plugins.microbot.supplies.GameSupplies;
import net.runelite.client.plugins.microbot.supplies.SuppliesRun;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.BlockingEvent;
import net.runelite.client.plugins.microbot.BlockingEventPriority;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.Script;
import net.runelite.client.plugins.microbot.questhelper.QuestHelperConfig;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.input.InputArbiter;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;

/**
 * For when no quest is played. Other plugins wait while the kitten is looked after, because it is a blocking event.
 * While Quest Helper plays it does nothing: a blocking event could then come in the middle of a step.
 */
@Slf4j
public class CatCareScript extends Script implements BlockingEvent {
    private static final long STRETCH_MS = 150_000; // the game logs out who does nothing for five minutes

    private static final Map<String, Integer> REFILL = Map.of("Raw sardine", 5); // enough for an hour and a half
    private static final long REFILL_AGAIN_MS = 600_000; // when the bank had none, or it could not get there

    private CatCareConfig config;
    private volatile long noRefillBefore;
    private volatile boolean refilling;
    private long stretched;
    private WorldPoint home;
    private WorldPoint last;

    public boolean run(CatCareConfig config) {
        this.config = config;
        mainScheduledFuture = scheduledExecutorService.scheduleWithFixedDelay(() -> {
            try {
                if (refilling && !config.raise()) {
                    Rs2Walker.setTarget(null); // called off: don't walk on to the bank
                }
                if (!Microbot.isLoggedIn() || !super.run() || !config.raise() || isQuesting()) {
                    home = null;
                    return;
                }
                stayAwake();
            } catch (Exception ex) {
                log.warn("Cat Care failed", ex);
            }
        }, 0, 1_000, TimeUnit.MILLISECONDS);
        return true;
    }

    private void stayAwake() {
        WorldPoint at = Rs2Player.getWorldLocation();
        if (at == null) {
            return;
        }
        // A training plugin may be playing meanwhile, and that moves by itself or makes something.
        if (!at.equals(last) || Rs2Player.isAnimating()) {
            last = at;
            stretched = System.currentTimeMillis();
        }
        if (System.currentTimeMillis() - stretched < STRETCH_MS) {
            return;
        }
        Microbot.status = "Raising the kitten";
        stretched = System.currentTimeMillis();
        if (home == null || home.distanceTo(at) > 5) {
            home = at;
        }
        Rs2Walker.walkTo(at.equals(home) ? home.dx(-1) : home, 0);
    }

    static boolean isQuesting() {
        return Microbot.getConfigManager().getConfig(QuestHelperConfig.class).startStopQuestHelper();
    }

    private CatCarePlan.Do plan() {
        if (isQuesting() || InputArbiter.isHuman()) {
            return CatCarePlan.Do.NOTHING;
        }
        // Without raising it is the user's choice whether it follows, and it is only looked after.
        return CatCare.plan(config.raise(), config.raise() && Rs2Inventory.emptySlotCount() > 0, mayRefill());
    }

    /** Not from a rooftop, and not while another trip for supplies is under way. */
    private boolean mayRefill() {
        WorldPoint at = Rs2Player.getWorldLocation();
        return config.raise() && at != null && at.getPlane() == 0 && System.currentTimeMillis() >= noRefillBefore
                && !SuppliesRun.isRunning();
    }

    private void refill() {
        boolean some = false;
        refilling = true;
        try {
            some = new GameSupplies(() -> !config.raise() || isQuesting() || InputArbiter.isHuman(),
                    what -> log.info("Cat Care: {}", what)).refill(REFILL);
        } catch (RuntimeException e) {
            log.warn("Cat Care: no fish for the kitten: {}", e.getMessage());
        } finally {
            refilling = false;
        }
        noRefillBefore = some ? 0 : System.currentTimeMillis() + REFILL_AGAIN_MS;
        log.info("Cat Care: REFILL {}", some ? "done" : "did not work, the kitten waits in the bag");
    }

    @Override
    public boolean validate() {
        return plan() != CatCarePlan.Do.NOTHING;
    }

    @Override
    public boolean execute() {
        CatCarePlan.Do what = plan();
        if (what == CatCarePlan.Do.REFILL) {
            refill();
        } else {
            CatCare.act(what);
        }
        return true;
    }

    @Override
    public BlockingEventPriority priority() {
        return BlockingEventPriority.LOWEST;
    }
}
