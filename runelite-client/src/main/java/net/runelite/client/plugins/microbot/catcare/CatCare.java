package net.runelite.client.plugins.microbot.catcare;

import java.util.Locale;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.NPC;
import net.runelite.api.Quest;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.api.npc.models.Rs2NpcModel;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.plugins.microbot.util.dialogues.Rs2Dialogue;
import net.runelite.client.plugins.microbot.util.grandexchange.Rs2GrandExchange;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.inventory.Rs2ItemModel;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.shop.Rs2Shop;
import net.runelite.client.plugins.microbot.util.walker.Rs2PathApi;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;

import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

/**
 * Looks at the game for {@link CatCarePlan} and does what it says. While Quest Helper plays it is only called between
 * two steps, so it never cuts off a walk, a conversation or a click. See {@link CatCarePlugin} for the rest of the time.
 */
@Slf4j
public final class CatCare {
    /** Quests without a fight. Elsewhere a kitten goes in the bag. */
    static final Set<Integer> CALM_QUESTS = Set.of(Quest.RUNE_MYSTERIES.getId(), Quest.ROMEO__JULIET.getId(),
            Quest.TRIBAL_TOTEM.getId(), Quest.A_TAIL_OF_TWO_CATS.getId());
    private static final WorldPoint WANDERER = new WorldPoint(3316, 2849, 0); // she has to see the cat
    private static final int[] FISH = {ItemID.RAW_SARDINE, ItemID.TBWT_RAW_KARAMBWANJI};
    private static final String STROKE = "Stroke";
    private static final String MENU = "Shoo away"; // only in the kitten's own menu. Never to be clicked!
    private static final long AFTER_DANGER_MS = 15_000;
    private static final int ATTACKER_DISTANCE = 10;
    private static final int HEALTHY = 50;
    private static final int BESIDE = 2;
    private static final int PLAYTIME_MS = 8_000; // it plays for more than four seconds before the game says so

    private static volatile boolean on;
    private static volatile String follower;
    private static volatile int followerIndex;
    // Not known when the client starts, so then it counts as due: that costs one fish at most.
    private static volatile long sinceFed = CatCarePlan.FEED_AFTER;
    private static volatile long sincePlayed = CatCarePlan.STROKE_AFTER;
    private static volatile boolean wool;
    private static volatile long danger;
    private static volatile long tried;
    private static volatile int failures;
    private static long ticked;

    private CatCare() {
    }

    static void switchOn(boolean value) {
        on = value;
        follower = null;
        sinceFed = CatCarePlan.FEED_AFTER;
        sincePlayed = CatCarePlan.STROKE_AFTER;
        wool = false;
        failures = 0;
    }

    /** On the client thread, every game tick. Time only counts for a kitten that follows. */
    static void tick(NPC npc, long now) {
        follower = npc == null || npc.getName() == null ? null : npc.getName();
        followerIndex = npc == null ? -1 : npc.getIndex();
        long passed = Math.min(now - ticked, 2_000);
        ticked = now;
        if (isKitten(follower)) {
            sinceFed += passed;
            sincePlayed += passed;
        }
    }

    /** To remember across a restart of the client. */
    static String timers() {
        return sinceFed + "," + sincePlayed + "," + wool;
    }

    static void restore(String timers) {
        String[] t = timers == null ? new String[0] : timers.split(",");
        try {
            if (t.length == 3) {
                long fed = Long.parseLong(t[0]);
                sincePlayed = Long.parseLong(t[1]);
                sinceFed = fed;
                wool = Boolean.parseBoolean(t[2]);
            }
        } catch (NumberFormatException e) {
            log.warn("Cat Care: could not read when the kitten was last fed");
        }
    }

    /** The game's own words are surer than the clock. */
    static void heard(String message) {
        String low = message.toLowerCase(Locale.ROOT);
        if (low.contains("gobbles up the fish") || low.contains("laps up the milk")) {
            sinceFed = 0;
        } else if (low.contains("softly stroke your cat")) {
            sincePlayed = 0;
            wool = false;
        } else if (low.contains("kitten is hungry")) {
            sinceFed = Math.max(sinceFed, CatCarePlan.FEED_AFTER);
        } else if (low.contains("kitten is very hungry")) {
            sinceFed = Math.max(sinceFed, CatCarePlan.FEED_LATE);
        } else if (low.contains("kitten wants attention") || low.contains("kitten really wants attention")) {
            sincePlayed = Math.max(sincePlayed, CatCarePlan.WOOL_LATE);
        } else if (low.contains("got lonely and ran off") || low.contains("cat has run away")) {
            log.warn("Cat Care: the kitten has run away. Gertrude, west of Varrock, has another for 100 coins");
        }
    }

    /** True when it did something, and the quest should have another look first. */
    public static boolean betweenSteps(int questId) {
        WorldPoint at = Rs2Player.getWorldLocation();
        if (at == null || questId == Quest.GERTRUDES_CAT.getId()
                || questId == Quest.ICTHLARINS_LITTLE_HELPER.getId() && at.distanceTo(WANDERER) <= 20) {
            return false;
        }
        boolean needed = questId == Quest.ICTHLARINS_LITTLE_HELPER.getId(); // it has to follow into the pyramid
        return act(plan(CALM_QUESTS.contains(questId), !needed, false)); // a quest brings all the fish it needs
    }

    /** Takes a grown cat that follows into the bag. Only when asked: one that follows for hours becomes overgrown. */
    public static void collectGrown() {
        for (int i = 0; i < 3 && isCat(follower) && !isKitten(follower); i++) {
            act(CatCarePlan.Do.PICK_UP);
        }
    }

    static CatCarePlan.Do plan(boolean mayFollow, boolean mayCollect, boolean mayRefill) {
        String name = follower;
        boolean inBag = on && Rs2Inventory.contains(i -> isKitten(i.getName()));
        if (!on || !Microbot.isLoggedIn() || !isCat(name) && !inBag
                || System.currentTimeMillis() - tried < CatCarePlan.pause(failures)) {
            return CatCarePlan.Do.NOTHING;
        }
        CatCarePlan.View v = new CatCarePlan.View();
        v.kittenInBag = inBag;
        v.kittenFollows = isKitten(name);
        v.grownCatFollows = isCat(name) && !isKitten(name);
        v.near = isCat(name) && beside() != null;
        v.mayFollow = mayFollow;
        v.mayCollect = mayCollect;
        v.mayRefill = mayRefill;
        v.danger = isDangerous();
        v.window = isWindowOpen();
        v.busy = Rs2Player.isMoving() || Rs2Player.isAnimating();
        v.fish = Rs2Inventory.contains(FISH);
        v.room = Rs2Inventory.emptySlotCount() > 0;
        v.wool = wool;
        v.sinceFed = sinceFed;
        v.sincePlayed = sincePlayed;
        return CatCarePlan.next(v);
    }

    private static boolean isDangerous() {
        long now = System.currentTimeMillis();
        if (Rs2Player.isInCombat() || Rs2Player.getHealthPercentage() < HEALTHY || Rs2Dialogue.isInCutScene()
                || Rs2PathApi.isInWilderness(Rs2Player.getWorldLocation())
                || Microbot.getRs2NpcCache().query().within(ATTACKER_DISTANCE).toList().stream()
                .anyMatch(Rs2NpcModel::isAttackingPlayer)) {
            danger = now;
        }
        return now - danger < AFTER_DANGER_MS;
    }

    private static boolean isWindowOpen() {
        return Rs2Dialogue.isInDialogue() && !Rs2Dialogue.hasDialogueOption(MENU, true)
                || Rs2Bank.isOpen() || Rs2GrandExchange.isOpen() || Rs2Shop.isOpen();
    }

    /** One at a time: the quest's thread and the plugin's own both come here. */
    static synchronized boolean act(CatCarePlan.Do what) {
        if (what == CatCarePlan.Do.NOTHING) {
            return false;
        }
        tried = System.currentTimeMillis();
        boolean done = what == CatCarePlan.Do.SET_DOWN ? setDown() : with(what);
        failures = done ? 0 : failures + 1;
        log.info("Cat Care: {} {}", what, done ? "done"
                : "did not work, next try in " + CatCarePlan.pause(failures) / 1_000 + " s");
        return true;
    }

    private static boolean setDown() {
        Rs2ItemModel kitten = Rs2Inventory.get(i -> isKitten(i.getName()));
        return kitten != null && Rs2Inventory.interact(kitten, "Drop")
                && sleepUntil(() -> isKitten(follower), 3_000);
    }

    /** The cat, once it has caught up with us and stands where we can get to it. */
    private static Rs2NpcModel beside() {
        int index = followerIndex;
        WorldPoint at = Rs2Player.getWorldLocation();
        Rs2NpcModel cat = Microbot.getRs2NpcCache().query().where(n -> n.getIndex() == index).nearest(ATTACKER_DISTANCE);
        if (at == null || cat == null || !isCat(cat.getName())) {
            return null;
        }
        WorldPoint its = cat.getWorldLocation();
        return its != null && its.getPlane() == at.getPlane() && its.distanceTo(at) <= BESIDE && cat.isReachable()
                ? cat : null;
    }

    /** Another script's walk goes on clicking while we act, and then neither works. It starts again by itself after. */
    private static void standStill() {
        if (Rs2Player.isMoving()) {
            Rs2Walker.clearWalkingRoute("catcare");
        }
        sleepUntil(() -> !Rs2Player.isMoving() && !Rs2Player.isAnimating(), 8_000);
        sleepUntil(() -> beside() != null, 2_500);
    }

    private static boolean with(CatCarePlan.Do what) {
        standStill();
        Rs2NpcModel cat = beside();
        if (cat == null) {
            return false; // it ran off again since we decided
        }
        switch (what) {
            case PICK_UP:
                return cat.click("Pick-up") && sleepUntil(() -> follower == null, 3_000);
            case FEED:
                return feed(cat);
            default:
                return Rs2Inventory.contains(ItemID.BALL_OF_WOOL) ? playWithWool(cat) : stroke(cat) && stroke(cat);
        }
    }

    private static boolean feed(Rs2NpcModel cat) {
        Rs2ItemModel fish = Rs2Inventory.get(FISH);
        int before = Rs2Inventory.count(fish.getId());
        if (use(fish.getId(), cat) && sleepUntil(() -> Rs2Inventory.count(fish.getId()) < before, 3_600)) {
            sinceFed = 0;
            return true;
        }
        Rs2Inventory.deselect();
        return false;
    }

    private static boolean playWithWool(Rs2NpcModel cat) {
        if (use(ItemID.BALL_OF_WOOL, cat) && sleepUntil(Rs2Dialogue::isInDialogue, PLAYTIME_MS)) {
            wool = true;
            sincePlayed = 0;
            return finishTalk();
        }
        Rs2Inventory.deselect();
        return false;
    }

    private static boolean use(int item, Rs2NpcModel cat) {
        return Rs2Inventory.useItemOnNpc(item, cat.getNpc());
    }

    private static boolean stroke(Rs2NpcModel cat) {
        if (!Rs2Dialogue.hasDialogueOption(MENU, true) && !cat.click("Interact")) {
            return false;
        }
        if (!sleepUntil(() -> Rs2Dialogue.hasDialogueOption(STROKE, true), 3_600) || !Rs2Dialogue.clickOption(STROKE, true)
                || !sleepUntil(() -> !Rs2Dialogue.hasDialogueOption(MENU, true), 2_400)) {
            return false;
        }
        sleepUntil(Rs2Dialogue::hasContinue, 1_800);
        wool = false;
        sincePlayed = 0;
        return finishTalk();
    }

    private static boolean finishTalk() {
        for (int i = 0; i < 6 && Rs2Dialogue.isInDialogue(); i++) {
            Rs2Dialogue.clickContinue();
            sleepUntil(() -> !Rs2Dialogue.hasContinue(), 1_200);
            sleepUntil(Rs2Dialogue::hasContinue, 600);
        }
        return !Rs2Dialogue.isInDialogue();
    }

    static boolean isKitten(String name) {
        return name != null && name.toLowerCase(Locale.ROOT).endsWith("kitten");
    }

    static boolean isCat(String name) {
        return isKitten(name) || name != null && name.toLowerCase(Locale.ROOT).endsWith("cat");
    }
}
