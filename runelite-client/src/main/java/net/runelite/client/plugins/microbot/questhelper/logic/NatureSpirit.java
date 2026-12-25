package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.api.npc.models.Rs2NpcModel;
import net.runelite.client.plugins.microbot.api.tileobject.models.Rs2TileObjectModel;
import net.runelite.client.plugins.microbot.questhelper.logic.NatureSpiritPlan.Act;
import net.runelite.client.plugins.microbot.questhelper.logic.NatureSpiritPlan.Place;
import net.runelite.client.plugins.microbot.questhelper.logic.NatureSpiritPlan.View;
import net.runelite.client.plugins.microbot.util.combat.Rs2Combat;
import net.runelite.client.plugins.microbot.util.dialogues.Rs2Dialogue;
import net.runelite.client.plugins.microbot.util.equipment.Rs2Equipment;
import net.runelite.client.plugins.microbot.util.grounditem.Rs2GroundItem;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.inventory.Rs2ItemModel;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.tile.Rs2Tile;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;
import net.runelite.client.plugins.microbot.util.widget.Rs2Widget;

import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

/**
 * Plays all of Nature Spirit. {@link NatureSpiritPlan} decides what to do; this looks at the game, does it, and waits
 * for the result. Quest Helper only fetches the amulet and the sickle.
 */
@Slf4j
public class NatureSpirit extends BaseQuest {
    private static final WorldPoint DREZEL = new WorldPoint(3439, 9896, 0);
    private static final WorldPoint TRAPDOOR = new WorldPoint(3422, 3484, 0);
    private static final int[] FRESH_PLANTS = {ObjectID.LOG_DRUIDICSPIRIT, ObjectID.BRANCH_DRUIDICSPIRIT, ObjectID.PEARTREE_DRUIDICSPIRIT};
    private static final int[] IN_BLOOM = {ObjectID.LOG_DRUIDICSPIRIT2, ObjectID.BRANCH_DRUIDICSPIRIT2, ObjectID.PEARTREE_DRUIDICSPIRIT2};
    private static final int[] BOUNTY = {ItemID.MORTMYREMUSHROOM, ItemID.MORTMYREBUDDINGSTEM, ItemID.MORTMYREPEAR};
    /** Not needed: Filliman never takes the food, and ghasts turn it into rotten food. */
    private static final List<String> JUNK = List.of("meat pie", "apple pie", "rotten food");
    private static final int SCENE = 45;
    /** One bloom costs up to six points. */
    private static final int BLOOM_COSTS = 6;

    private final Set<String> given = new HashSet<>();
    private Boolean brown;
    private Boolean grey;
    private Act last;

    @Override
    public boolean executeCustomLogic() {
        WorldPoint at = Rs2Player.getWorldLocation();
        if (at == null) {
            return false;
        }
        int stage = stage();
        if (stage < 40) {
            brown = grey = null;
        }
        if (Rs2Dialogue.isInDialogue()) {
            return talk();
        }
        given.clear();
        View view = look(stage, at);
        Act act = NatureSpiritPlan.next(view);
        if (act == Act.GET_KIT || act == Act.NOTHING) {
            return true;
        }
        if (act != last) {
            log.info("Nature Spirit {}: {}", stage, act);
            last = act;
        }
        Microbot.status = "Nature Spirit: " + act.name().toLowerCase().replace('_', ' ');
        carryOut(act, at);
        return false;
    }

    /** True hands an unknown question over to Quest Helper and the watcher. */
    private boolean talk() {
        if (Rs2Dialogue.hasContinue()) {
            Rs2Dialogue.clickContinue();
            sleepUntil(() -> !Rs2Dialogue.hasContinue(), 1_200);
            return false;
        }
        List<String> options = Rs2Dialogue.getDialogueOptions().stream().map(Widget::getText)
                .map(o -> o.replaceFirst("^\\[\\d+] ", "")).collect(Collectors.toList());
        if (options.isEmpty()) {
            return false;
        }
        String answer = NatureSpiritPlan.answer(last == null ? Act.NOTHING : last, options, given);
        if (answer == null) {
            return true;
        }
        given.add(answer);
        Rs2Dialogue.keyPressForDialogueOption(answer);
        sleepUntil(() -> !Rs2Dialogue.hasDialogueOption(answer), 1_800);
        return false;
    }

    private static int stage() {
        return Microbot.getVarbitPlayerValue(VarPlayerID.DRUIDSPIRIT);
    }

    private View look(int stage, WorldPoint at) {
        View v = new View();
        v.stage = stage;
        v.place = NatureSpiritPlan.placeOf(at);
        v.wearsAmulet = Rs2Equipment.isWearing(ItemID.AMULET_OF_GHOSTSPEAK);
        v.hasAmulet = Rs2Inventory.hasItem(ItemID.AMULET_OF_GHOSTSPEAK);
        v.hasSickle = Rs2Inventory.hasItem(ItemID.SILVER_SICKLE);
        v.hasBlessedSickle = Rs2Inventory.hasItem(ItemID.SILVER_SICKLE_BLESSED);
        v.hasMirror = Rs2Inventory.hasItem(ItemID.MIRROR);
        v.hasJournal = Rs2Inventory.hasItem(ItemID.FILLIMAN_JOURNAL);
        v.hasSpell = Rs2Inventory.hasItem(ItemID.BLOOM_SPELL);
        v.hasUsedSpell = Rs2Inventory.hasItem(ItemID.USED_BLOOM_SPELL);
        v.hasFungus = Rs2Inventory.hasItem(ItemID.MORTMYREMUSHROOM);
        v.pouchFilled = Rs2Inventory.hasItem(ItemID.DRUID_POUCH);
        v.hasPouch = v.pouchFilled || Rs2Inventory.hasItem(ItemID.DRUID_POUCH_EMPTY);
        v.bounty = bounty();
        v.freeSlots = Rs2Inventory.emptySlotCount();
        v.junk = Rs2Inventory.count(NatureSpirit::isJunk);
        v.filliman = npc(NpcID.FILLIMAN_TARLOCK_SPIRIT, 12) != null;
        v.spirit = npc(NpcID.FILLIMAN_TARLOCK_NS, 12) != null;
        v.hiddenGhast = npc(NpcID.GHAST_INVIS, 15) != null;
        v.visibleGhast = npc(NpcID.GHAST_VIS, 12) != null;
        v.mirrorOnGround = v.place == Place.ISLAND && Rs2GroundItem.exists(ItemID.MIRROR, 10);
        v.pickable = v.place == Place.SWAMP && inBloom(stage) != null;
        v.onOrange = at.equals(NatureSpiritPlan.CAMP);
        v.brown = brown;
        v.grey = grey;
        return v;
    }

    private void carryOut(Act act, WorldPoint at) {
        switch (act) {
            case WEAR_AMULET:
                Rs2Inventory.wear(ItemID.AMULET_OF_GHOSTSPEAK);
                sleepUntil(() -> Rs2Equipment.isWearing(ItemID.AMULET_OF_GHOSTSPEAK), 1_800);
                break;
            case MAKE_ROOM:
                int before = Rs2Inventory.emptySlotCount();
                Rs2Inventory.drop(NatureSpirit::isJunk);
                sleepUntil(() -> Rs2Inventory.emptySlotCount() > before, 1_800);
                break;
            case TALK_TO_DREZEL:
                goToDrezel(at);
                break;
            case GO_TO_ISLAND:
                goToIsland(at);
                break;
            case GO_TO_SWAMP:
                if (NatureSpiritPlan.placeOf(at) == Place.ISLAND) {
                    Rs2Walker.walkTo(NatureSpiritPlan.BRIDGE, 1);
                } else {
                    goThroughGate(at);
                }
                break;
            case SUMMON:
                click(ObjectID.GROTTO_DOOR_DRUIDICSPIRIT, "Enter",
                        () -> npc(NpcID.FILLIMAN_TARLOCK_SPIRIT, 12) != null || Rs2Dialogue.isInDialogue());
                break;
            case ENTER_GROTTO:
                click(ObjectID.GROTTO_DOOR_DRUIDICSPIRIT, "Enter", () -> isAt(Place.GROTTO));
                break;
            case LEAVE_GROTTO:
                // The grotto has a green twin once the quest is done, with another way out
                click(object(ObjectID.UNDERGROUND_ROOTWALL_DOOR, ObjectID.UNDERGROUND_ROOTWALL_DOOR_GREEN), null,
                        () -> !isAt(Place.GROTTO));
                break;
            case SEARCH_ALTAR:
                click(ObjectID.DRUIDIC_SPIRIT_GROTTO, "Search", Rs2Dialogue::isInDialogue);
                break;
            case TALK_TO_FILLIMAN:
            case ASK_FOR_SPELL:
                talkTo(npc(NpcID.FILLIMAN_TARLOCK_SPIRIT, 12));
                break;
            case TALK_TO_SPIRIT:
                talkTo(npc(NpcID.FILLIMAN_TARLOCK_NS, 12));
                break;
            case TAKE_BOWL:
                take(ItemID.BOWL_EMPTY_FILLIMAN, () -> Rs2GroundItem.exists(ItemID.MIRROR, 10));
                break;
            case TAKE_MIRROR:
                take(ItemID.MIRROR, () -> Rs2Inventory.hasItem(ItemID.MIRROR));
                break;
            case SHOW_MIRROR:
                giveFilliman(ItemID.MIRROR);
                break;
            case GIVE_JOURNAL:
                giveFilliman(ItemID.FILLIMAN_JOURNAL);
                break;
            case SEARCH_TREE:
                click(ObjectID.GROTTO_DRUIDICSPIRIT, "Search",
                        () -> Rs2Inventory.hasItem(ItemID.FILLIMAN_JOURNAL) || Rs2Dialogue.isInDialogue());
                break;
            case CAST_SPELL:
                bloom(ItemID.BLOOM_SPELL, "cast", at);
                break;
            case USE_SICKLE:
                bloom(ItemID.SILVER_SICKLE_BLESSED, "bloom", at);
                break;
            case PICK:
                int had = bounty();
                click(inBloom(stage()), "Pick", () -> bounty() > had);
                break;
            case PLACE_FUNGUS:
                if (place(ItemID.MORTMYREMUSHROOM, ObjectID.STONEDISC_DS_NATURE)) {
                    brown = true;
                }
                break;
            case PLACE_SPELL:
                if (place(Rs2Inventory.hasItem(ItemID.USED_BLOOM_SPELL) ? ItemID.USED_BLOOM_SPELL : ItemID.BLOOM_SPELL,
                        ObjectID.STONEDISC_DS_SPIRIT)) {
                    grey = true;
                }
                break;
            case LOOK_AT_BROWN:
                brown = isComplete(ObjectID.STONEDISC_DS_NATURE);
                break;
            case LOOK_AT_GREY:
                grey = isComplete(ObjectID.STONEDISC_DS_SPIRIT);
                break;
            case STAND_ON_ORANGE:
                Rs2Walker.walkFastCanvas(NatureSpiritPlan.CAMP);
                sleepUntil(() -> NatureSpiritPlan.CAMP.equals(Rs2Player.getWorldLocation()), 3_000);
                break;
            case FILL_POUCH:
                Rs2Inventory.interact(ItemID.DRUID_POUCH_EMPTY, "Fill");
                sleepUntil(() -> Rs2Inventory.hasItem(ItemID.DRUID_POUCH), 2_400);
                break;
            case REVEAL_GHAST:
                Rs2NpcModel hidden = npc(NpcID.GHAST_INVIS, 15);
                useOn(ItemID.DRUID_POUCH, hidden, () -> npc(NpcID.GHAST_VIS, 12) != null);
                break;
            case ATTACK_GHAST:
                Rs2NpcModel ghast = npc(NpcID.GHAST_VIS, 12);
                if (ghast != null && !Rs2Combat.inCombat()) {
                    ghast.click("Attack");
                }
                sleepUntil(() -> npc(NpcID.GHAST_VIS, 12) == null || needsFood(), 3_000);
                break;
            case FIND_GHAST:
                findGhast(at);
                break;
            default:
                break;
        }
    }

    private static void goToDrezel(WorldPoint at) {
        Rs2NpcModel drezel = npc(NpcID.PRIESTPERILTRAPPEDMONK_VIS, 10);
        if (drezel != null) {
            talkTo(drezel);
            return;
        }
        // Only the open trapdoor is on the walker's map
        Rs2TileObjectModel closed = at.distanceTo(TRAPDOOR) <= 8 ? object(ObjectID.PIPEASTSIDETRAPDOOR) : null;
        if (closed != null && closed.hasAction("Open")) {
            click(closed, "Open", () -> object(ObjectID.PIPEASTSIDETRAPDOOR_OPEN) != null);
            return;
        }
        Rs2Walker.walkTo(at.getY() < 3480 && at.getY() > 3300 && at.distanceTo(TRAPDOOR) > 8 ? TRAPDOOR : DREZEL, 3);
    }

    private static void goToIsland(WorldPoint at) {
        if (NatureSpiritPlan.placeOf(at) == Place.SWAMP) {
            Rs2Walker.walkTo(NatureSpiritPlan.CAMP, 2);
        } else {
            goThroughGate(at);
        }
    }

    /** Filliman only shows himself to those who came in by the gate, and the gate asks if you are sure. */
    private static void goThroughGate(WorldPoint at) {
        if (at.distanceTo(NatureSpiritPlan.GATE) > 4) {
            Rs2Walker.walkTo(NatureSpiritPlan.GATE, 2);
            return;
        }
        if (Rs2Widget.hasWidget("Enter the swamp")) {
            Rs2Widget.clickWidget("Enter the swamp");
            sleepUntil(() -> isAt(Place.SWAMP), 3_000);
            return;
        }
        click(object(ObjectID.MORTMYRE_METALGATECLOSED_L, ObjectID.MORTMYRE_METALGATECLOSED_R), "Open",
                () -> isAt(Place.SWAMP) || Rs2Dialogue.isInDialogue() || Rs2Widget.hasWidget("Enter the swamp"));
    }

    private static void bloom(int item, String action, WorldPoint at) {
        List<WorldPoint> plants = Microbot.getRs2TileObjectCache().query().withIds(plantsFor(stage(), FRESH_PLANTS))
                .within(SCENE).toList().stream().map(Rs2TileObjectModel::getWorldLocation).collect(Collectors.toList());
        WorldPoint spot = NatureSpiritPlan.bestSpot(plants, Rs2Tile.getReachableTilesFromTile(at, 25));
        if (spot == null) {
            WorldPoint nearest = plants.stream().min(java.util.Comparator.comparingInt(at::distanceTo))
                    .orElse(new WorldPoint(3440, 3400, 0));
            Rs2Walker.walkTo(nearest, 2);
            return;
        }
        if (!spot.equals(at)) {
            Rs2Walker.walkTo(spot, 0);
            return;
        }
        if (Rs2Player.getBoostedSkillLevel(Skill.PRAYER) < BLOOM_COSTS) {
            Rs2Player.drinkPrayerPotionAt(BLOOM_COSTS);
            sleepUntil(() -> Rs2Player.getBoostedSkillLevel(Skill.PRAYER) >= BLOOM_COSTS, 1_800);
        }
        Rs2ItemModel tool = Rs2Inventory.get(item);
        String name = tool == null ? null : tool.getAction(action);
        if (name == null) {
            log.warn("Nature Spirit: no '{}' on item {}", action, item);
            return;
        }
        Rs2Inventory.interact(tool, name);
        sleepUntil(() -> inBloom(stage()) != null || Rs2Dialogue.isInDialogue(), 3_000);
    }

    /** They roam: walk to one in view, or else up and down the way between the bridge and the gate. */
    private static void findGhast(WorldPoint at) {
        Rs2NpcModel far = npc(NpcID.GHAST_INVIS, SCENE);
        if (far != null) {
            Rs2Walker.walkTo(far.getWorldLocation(), 5);
            return;
        }
        Rs2Walker.walkTo(at.getY() < 3390 ? NatureSpiritPlan.GATE.dy(-6) : NatureSpiritPlan.BRIDGE, 6);
    }

    /** The puzzle takes a fungus only; for the pouch anything will do. */
    private static int[] plantsFor(int stage, int[] plants) {
        return stage < 60 ? new int[]{plants[0]} : plants;
    }

    private static Rs2TileObjectModel inBloom(int stage) {
        return Microbot.getRs2TileObjectCache().query().withIds(plantsFor(stage, IN_BLOOM)).within(6)
                .toList().stream().filter(Rs2TileObjectModel::isReachable).findFirst().orElse(null);
    }

    private static int bounty() {
        return Rs2Inventory.count(i -> java.util.Arrays.stream(BOUNTY).anyMatch(id -> id == i.getId()));
    }

    private static boolean isJunk(Rs2ItemModel item) {
        return item.getName() != null && JUNK.contains(item.getName().toLowerCase());
    }

    /** The watcher eats; do not stand in the way of it. */
    private static boolean needsFood() {
        return Rs2Player.getBoostedSkillLevel(Skill.HITPOINTS) * 2 <= Rs2Player.getRealSkillLevel(Skill.HITPOINTS);
    }

    private static boolean isAt(Place place) {
        WorldPoint at = Rs2Player.getWorldLocation();
        return at != null && NatureSpiritPlan.placeOf(at) == place;
    }

    private static Rs2NpcModel npc(int id, int distance) {
        return Microbot.getRs2NpcCache().query().withId(id).nearest(distance);
    }

    private static Rs2TileObjectModel object(int... ids) {
        return Microbot.getRs2TileObjectCache().query().withIds(ids).nearest(15);
    }

    private static void click(int id, String action, BooleanSupplier done) {
        click(object(id), action, done);
    }

    private static void click(Rs2TileObjectModel object, String action, BooleanSupplier done) {
        if (object == null) {
            return;
        }
        if (action == null) {
            object.click();
        } else {
            object.click(action);
        }
        sleepUntil(done, 5_000);
    }

    private static void talkTo(Rs2NpcModel npc) {
        if (npc != null) {
            npc.click("Talk-to");
            sleepUntil(Rs2Dialogue::isInDialogue, 5_000);
        }
    }

    private static void take(int item, BooleanSupplier done) {
        Rs2GroundItem.interact(item, "Take", 10);
        sleepUntil(done, 4_000);
    }

    private static void giveFilliman(int item) {
        useOn(item, npc(NpcID.FILLIMAN_TARLOCK_SPIRIT, 12), Rs2Dialogue::isInDialogue);
    }

    private static void useOn(int item, Rs2NpcModel npc, BooleanSupplier done) {
        if (npc == null) {
            return;
        }
        Rs2Inventory.use(item);
        if (sleepUntil(Rs2Inventory::isItemSelected, 1_000)) {
            npc.click();
            sleepUntil(done, 5_000);
        }
    }

    private static boolean place(int item, int stone) {
        Rs2TileObjectModel target = object(stone);
        Rs2Inventory.use(item);
        if (target == null || !sleepUntil(Rs2Inventory::isItemSelected, 1_000)) {
            return false;
        }
        target.click();
        return sleepUntil(() -> !Rs2Inventory.hasItem(item), 4_000);
    }

    /** What the stone says when searched, or null when it says nothing. */
    private static Boolean isComplete(int stone) {
        click(stone, "Search", Rs2Dialogue::isInDialogue);
        String text = Rs2Dialogue.getDialogueText();
        return text == null || !text.contains("symbol") ? null : text.contains("complete");
    }
}
