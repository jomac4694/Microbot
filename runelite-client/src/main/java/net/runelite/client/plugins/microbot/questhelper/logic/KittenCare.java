package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.Set;
import net.runelite.api.Quest;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.api.npc.models.Rs2NpcModel;
import net.runelite.client.plugins.microbot.questhelper.collections.NpcCollections;
import net.runelite.client.plugins.microbot.util.dialogues.Rs2Dialogue;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.inventory.Rs2ItemModel;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;

import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

/**
 * A kitten only grows while it walks along, but is lost when the player dies or it goes hungry. So it walks along on
 * quests without fights, while the hub's Kitten Tracker is on to feed and stroke it and there is fish. Otherwise it goes
 * in the bag, and so does a grown cat, which would become overgrown.
 */
public final class KittenCare {
    enum Do { NOTHING, SET_DOWN, PICK_UP }

    static final Set<Integer> SAFE = Set.of(Quest.TRIBAL_TOTEM.getId(), Quest.A_TAIL_OF_TWO_CATS.getId());
    private static final WorldPoint WANDERER = new WorldPoint(3316, 2849, 0); // she has to see the cat
    private static final int[] FISH = {ItemID.RAW_SARDINE, ItemID.TBWT_RAW_KARAMBWANJI};
    private static final long RETRY_MS = 15_000;
    private static long tried;

    private KittenCare() {
    }

    static Do decide(boolean safeQuest, boolean fed, boolean kittenInBag, boolean kittenFollows, boolean catFollows) {
        boolean out = safeQuest && fed;
        if (catFollows || kittenFollows && !out) {
            return Do.PICK_UP;
        }
        return out && kittenInBag && !kittenFollows ? Do.SET_DOWN : Do.NOTHING;
    }

    /** True when it did something, and the quest should have another look first. */
    public static boolean look(int questId) {
        WorldPoint at = Rs2Player.getWorldLocation();
        if (at == null || System.currentTimeMillis() - tried < RETRY_MS || Rs2Dialogue.isInDialogue() || Rs2Player.isInCombat()
                || questId == Quest.GERTRUDES_CAT.getId()
                || questId == Quest.ICTHLARINS_LITTLE_HELPER.getId() && at.distanceTo(WANDERER) <= 20) {
            return false;
        }
        Rs2NpcModel follower = Microbot.getRs2NpcCache().query()
                .where(n -> NpcCollections.getCats().contains(n.getId()) && n.isInteractingWithPlayer()).nearest(8);
        boolean kitten = follower != null && isKitten(follower.getName());
        Rs2ItemModel inBag = Rs2Inventory.get(i -> isKitten(i.getName()));
        Do what = decide(SAFE.contains(questId), isTrackerOn() && Rs2Inventory.contains(FISH), inBag != null, kitten,
                follower != null && !kitten);
        if (what == Do.NOTHING || what == Do.PICK_UP && Rs2Inventory.emptySlotCount() == 0) {
            return false;
        }
        tried = System.currentTimeMillis();
        if (what == Do.SET_DOWN) {
            Rs2Inventory.interact(inBag, "Drop");
            sleepUntil(() -> Rs2Inventory.get(i -> isKitten(i.getName())) == null, 2_400);
        } else {
            int free = Rs2Inventory.emptySlotCount();
            follower.click("Pick-up");
            sleepUntil(() -> Rs2Inventory.emptySlotCount() < free, 3_000);
        }
        return true;
    }

    static boolean isKitten(String name) {
        return name != null && name.toLowerCase().endsWith("kitten");
    }

    /** From the hub, so there is no class to ask for. */
    private static boolean isTrackerOn() {
        return Microbot.getPluginManager().getPlugins().stream()
                .anyMatch(p -> p.getClass().getSimpleName().equals("KittenPlugin") && Microbot.getPluginManager().isPluginActive(p));
    }
}
