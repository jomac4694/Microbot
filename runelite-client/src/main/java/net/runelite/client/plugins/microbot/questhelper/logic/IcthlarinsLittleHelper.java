package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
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
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.api.npc.models.Rs2NpcModel;
import net.runelite.client.plugins.microbot.api.tileobject.models.Rs2TileObjectModel;
import net.runelite.client.plugins.microbot.questhelper.collections.ItemCollections;
import net.runelite.client.plugins.microbot.questhelper.collections.NpcCollections;
import net.runelite.client.plugins.microbot.questhelper.logic.IcthlarinPlan.Act;
import net.runelite.client.plugins.microbot.questhelper.logic.IcthlarinPlan.Place;
import net.runelite.client.plugins.microbot.questhelper.logic.IcthlarinPlan.View;
import net.runelite.client.plugins.microbot.questhelper.requirements.npc.FollowerRequirement;
import net.runelite.client.plugins.microbot.util.dialogues.Rs2Dialogue;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.inventory.Rs2ItemModel;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;
import net.runelite.client.plugins.microbot.util.widget.Rs2Widget;

import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

/**
 * Plays all of Icthlarin's Little Helper. {@link IcthlarinPlan} decides what to do; this looks at the game, does it, and
 * waits for the result.
 */
@Slf4j
public class IcthlarinsLittleHelper extends BaseQuest {
    private static final int TILE_GAME = 147;
    private static final int FIRST_TILE = 4;
    private static final int CUTSCENE = 4606;
    private static final int EMBALMER_DONE = 7;
    private static final int CEREMONY = 15;
    private static final WorldPoint WANDERER = new WorldPoint(3316, 2849, 0);
    private static final WorldPoint ROCK = new WorldPoint(3324, 2856, 0);
    private static final WorldPoint PYRAMID = new WorldPoint(3295, 2780, 0);
    private static final WorldPoint PIT_SOUTH = new WorldPoint(3292, 9193, 0);
    private static final WorldPoint PIT_NORTH = new WorldPoint(3292, 9197, 0);
    private static final WorldPoint WEST_DOOR = new WorldPoint(3280, 9199, 0);
    private static final WorldPoint EAST_DOOR = new WorldPoint(3306, 9199, 0);
    private static final int[] DOORS = {ObjectID.ICTHALARINS_ANCIENT_TEMPLE_DOOR_1, ObjectID.ICTHALARINS_ANCIENT_TEMPLE_DOOR_2,
            ObjectID.ICTHALARINS_ANCIENT_TEMPLE_DOOR_ESCAPE};
    /** Those that use magic come last. */
    private static final int[] BITERS = {NpcID.ICS_LITTLE_HET, NpcID.ICS_LITTLE_SCABARAS};
    private static final int[] CASTERS = {NpcID.ICS_LITTLE_APMEKEN, NpcID.ICS_LITTLE_CRONDIS, NpcID.ICS_LITTLE_POSSESSEDPRIEST};
    /** By what the game says about whose jar it was: 1 Het, 2 Scabaras, 3 Apmeken, 4 Crondis. */
    private static final int[] POTS = {ObjectID.ICS_LITTLE_POT_LIVER_MULTI, ObjectID.ICS_LITTLE_POT_STOMACH_MULTI,
            ObjectID.ICS_LITTLE_POT_INTESTINES_MULTI, ObjectID.ICS_LITTLE_POT_LUNGS_MULTI};
    private static final Map<Integer, WorldPoint> JAR_PLACES = Map.of(
            ItemID.ICS_LITTLE_CANOPIC_JAR_INTESTINES, new WorldPoint(3286, 9193, 0),
            ItemID.ICS_LITTLE_CANOPIC_JAR_LIVER, new WorldPoint(3286, 9194, 0),
            ItemID.ICS_LITTLE_CANOPIC_JAR_LUNGS, new WorldPoint(3286, 9195, 0),
            ItemID.ICS_LITTLE_CANOPIC_JAR_STOMACH, new WorldPoint(3286, 9196, 0));

    private final Set<String> given = new HashSet<>();
    private int pots;
    private int walks;
    private Act last;
    private long warned;
    private long talked;

    @Override
    public boolean executeCustomLogic() {
        WorldPoint at = Rs2Player.getWorldLocation();
        if (at == null) {
            return false;
        }
        if (Rs2Dialogue.isInDialogue()) {
            talked = System.currentTimeMillis();
            return talk();
        }
        if (Microbot.getVarbitValue(CUTSCENE) > 0) {
            return false;
        }
        if (IcthlarinPlan.isOver(talked, System.currentTimeMillis())) {
            given.clear();
        }
        if (Microbot.getVarbitPlayerValue(VarPlayerID.POISON) > 0 && Rs2Inventory.hasItem("antipoison", false)) {
            Rs2Inventory.interact(i -> i.getName() != null && i.getName().toLowerCase().contains("antipoison"), "Drink");
            sleepUntil(() -> Microbot.getVarbitPlayerValue(VarPlayerID.POISON) <= 0, 1_800);
        }
        View view = look(at);
        Act act = IcthlarinPlan.next(view);
        if (act != last) {
            log.info("Icthlarin {}: {}", view.stage, act);
            last = act;
            walks = 0;
        }
        if (act == Act.MISSING_KIT && !view.hasCat) {
            if (System.currentTimeMillis() - warned > 30_000) {
                warned = System.currentTimeMillis();
                log.warn("Quest helper stopped: this quest needs a cat or kitten, and there is none in the bag");
            }
            return false;
        }
        if (act == Act.NOTHING || act == Act.MISSING_KIT) {
            return true; // Quest Helper gets the rest from the bank or the exchange
        }
        Microbot.status = "Icthlarin: " + act.name().toLowerCase().replace('_', ' ');
        carryOut(act, at, view);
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
        String answer = IcthlarinPlan.answer(options, given);
        if (answer == null) {
            return true;
        }
        given.add(answer);
        Rs2Dialogue.keyPressForDialogueOption(answer);
        sleepUntil(() -> !Rs2Dialogue.hasDialogueOption(answer), 1_800);
        return false;
    }

    private static View look(WorldPoint at) {
        View v = new View();
        v.stage = stage();
        v.place = IcthlarinPlan.placeOf(at);
        v.energy = Rs2Player.getRunEnergy();
        v.followed = isFollowed();
        v.hasCat = v.followed || cat() != null;
        v.nearWanderer = at.distanceTo(WANDERER) <= 10;
        v.hasTinderbox = Rs2Inventory.hasItem(ItemID.TINDERBOX);
        v.hasWaterskin = Rs2Inventory.hasItem(ItemID.WATER_SKIN4);
        v.hasLogs = Rs2Inventory.hasItem(ItemID.WILLOW_LOGS);
        v.hasSap = Rs2Inventory.hasItem(ItemID.ICS_LITTLE_SAP_BUCKET);
        v.hasSalt = Rs2Inventory.hasItem(ItemID.SLAYER_BAG_OF_SALT, ItemID.ICS_LITTLE_PILEOFSALT);
        v.hasBucket = Rs2Inventory.hasItem(ItemID.BUCKET_EMPTY);
        v.hasSaltwater = Rs2Inventory.hasItem(ItemID.ICS_LITTLE_SALTWATERBUCKET);
        v.hasLinen = Rs2Inventory.hasItem(ItemID.ICS_LITTLE_LINEN);
        v.hasJar = jar() != null;
        v.hasHolySymbol = Rs2Inventory.hasItem(ItemID.ICS_LITTLE_HOLY_SYMBOL);
        v.hasUnholySymbol = Rs2Inventory.hasItem(ItemID.ICS_LITTLE_UNHOLY_SYMBOL);
        v.puzzleOpen = isPuzzleOpen();
        v.enemy = enemy() != null;
        v.highPriestInside = v.place == Place.EAST_ROOM && npc(12, NpcID.ICS_LITTLE_HIPRIEST_CEREMONY_OP) != null;
        v.lowPrayer = Rs2Player.getBoostedSkillLevel(Skill.PRAYER) * 2 < Rs2Player.getRealSkillLevel(Skill.PRAYER);
        v.altar = v.stage == CEREMONY && v.lowPrayer && v.place == Place.CITY && altar() != null;
        boolean allGiven = Microbot.getVarbitValue(VarbitID.ICS_LITTLE_EMBALMER_MULTI) >= EMBALMER_DONE;
        v.metEmbalmer = Microbot.getVarbitValue(VarbitID.ICS_METEMBALMER) > 0;
        v.gaveSap = allGiven || Microbot.getVarbitValue(VarbitID.ICS_GOTSAP) > 0;
        v.gaveSalt = allGiven || Microbot.getVarbitValue(VarbitID.ICS_GOTSALT) > 0;
        v.gaveLinen = allGiven || Microbot.getVarbitValue(VarbitID.ICS_GOTLINEN) > 0;
        v.gaveLogs = Microbot.getVarbitValue(VarbitID.ICS_LITTLE_CARPENTER_MULTI) > 0;
        return v;
    }

    private void carryOut(Act act, WorldPoint at, View view) {
        switch (act) {
            case DROP_CAT:
                Rs2Inventory.interact(cat(), "Drop"); // it walks along then
                sleepUntil(IcthlarinsLittleHelper::isFollowed, 2_400);
                break;
            case TALK_TO_WANDERER:
                talkTo("Wanderer", WANDERER, at);
                break;
            case ENTER_ROCK:
                if (near(ROCK, at, 6)) {
                    click(object(ObjectID.ICS_LITTLE_ENTRANCE_MULTI), "Enter", () -> isAt(Place.CITY) || Rs2Dialogue.isInDialogue());
                }
                break;
            case TOUCH_DOOR:
            case OPEN_PYRAMID:
                if (near(PYRAMID, at, 4)) {
                    click(object(ObjectID.ICTHALARINS_TEMPLE_DOOR), act == Act.OPEN_PYRAMID ? "Open" : null,
                            () -> !isAt(Place.CITY) || Rs2Dialogue.isInDialogue());
                }
                break;
            case REST:
                if (Rs2Inventory.hasItem("Stamina potion", false)) {
                    int before = Rs2Player.getRunEnergy();
                    Rs2Inventory.interact("Stamina potion", "Drink", false);
                    sleepUntil(() -> Rs2Player.getRunEnergy() > before + 5, 1_800);
                } else {
                    sleepUntil(() -> Rs2Player.getRunEnergy() >= IcthlarinPlan.START_ENERGY || enemy() != null, 3_000);
                }
                break;
            case JUMP:
                if (near(PIT_SOUTH, at, 2)) {
                    click(object(ObjectID.ICS_LITTLE_PIT_TO), null, () -> !isAt(Place.SOUTH) || Rs2Dialogue.isInDialogue());
                }
                break;
            case JUMP_BACK:
                if (near(PIT_NORTH, at, 2)) {
                    click(object(ObjectID.ICS_LITTLE_PIT_FROM), null, () -> !isAt(Place.NORTH) || Rs2Dialogue.isInDialogue());
                }
                break;
            case OPEN_WEST:
                goThrough(WEST_DOOR, at);
                break;
            case OPEN_EAST:
                goThrough(EAST_DOOR, at);
                break;
            case LEAVE_ROOM:
                goThrough(view.place == Place.WEST_ROOM ? WEST_DOOR : EAST_DOOR, at);
                break;
            case LEAVE_PYRAMID:
                WorldPoint ladder = new WorldPoint(3277, 9171, 0);
                if (near(ladder, at, 3)) {
                    click(object(ObjectID.ICS_LADDER), null, () -> isAt(Place.CITY) || Rs2Dialogue.isInDialogue());
                }
                break;
            case TURN_TILE:
                turnTile();
                break;
            case TALK_TO_SPHINX:
                talkTo("Sphinx", new WorldPoint(3301, 2785, 0), at);
                break;
            case TALK_TO_HIGH_PRIEST:
                talkTo("High Priest", new WorldPoint(3281, 2772, 0), at);
                break;
            case TALK_TO_CARPENTER:
                talkTo("Carpenter", new WorldPoint(3313, 2770, 0), at);
                break;
            case TALK_TO_EMBALMER:
                talkTo("Embalmer", new WorldPoint(3287, 2755, 0), at);
                break;
            case BUY_LINEN:
                talkTo("Raetul", new WorldPoint(3313, 2787, 0), at);
                break;
            case TALK_IN_PYRAMID:
                talkTo(npc(12, NpcID.ICS_LITTLE_HIPRIEST_CEREMONY_OP));
                break;
            case TAKE_JAR:
                takeJar();
                break;
            case FIGHT:
                Rs2NpcModel enemy = enemy();
                if (enemy != null && !Rs2Player.isInteracting()) {
                    enemy.click("Attack");
                }
                sleepUntil(() -> enemy() == null || Rs2Dialogue.isInDialogue(), 2_400);
                break;
            case DROP_JAR:
                putBack(at);
                break;
            case PRAY:
                click(altar(), "Pray-at", () -> Rs2Player.getBoostedSkillLevel(Skill.PRAYER) >= Rs2Player.getRealSkillLevel(Skill.PRAYER));
                break;
            case FILL_BUCKET:
                if (near(new WorldPoint(3286, 2807, 0), at, 4)) {
                    useOn(ItemID.BUCKET_EMPTY, object(ObjectID.ICTHALARINS_WATERS_EDGE));
                }
                break;
            case USE_SUNTRAP:
                if (near(new WorldPoint(3305, 2756, 0), at, 4)) {
                    useOn(ItemID.ICS_LITTLE_SALTWATERBUCKET, object(ObjectID.ICTHALARINS_SUNTRAP_CENTRE));
                }
                break;
            case HIDE_SYMBOL:
                useOn(ItemID.ICS_LITTLE_UNHOLY_SYMBOL, object(ObjectID.DESERTTREASURE_SARCOPHIGI_WALL));
                break;
            default:
                break;
        }
    }

    private static void turnTile() {
        int before = tilesToTurn();
        int clicks = IcthlarinPlan.solve(before);
        if (clicks > 0) {
            Rs2Widget.clickWidget(TILE_GAME, FIRST_TILE + Integer.numberOfTrailingZeros(clicks));
        } else if (clicks < 0) {
            log.warn("Icthlarin: can't solve tiles {}", Integer.toBinaryString(before));
        }
        sleepUntil(() -> tilesToTurn() != before || !isPuzzleOpen(), 1_800);
    }

    private static int tilesToTurn() {
        int tiles = 0;
        for (int i = 0; i < IcthlarinPlan.ROWS * IcthlarinPlan.COLUMNS; i++) {
            tiles |= (Microbot.getVarbitValue(VarbitID.ICS_TILE1 + i) & 1) << i;
        }
        return tiles;
    }

    private static boolean isPuzzleOpen() {
        return Rs2Widget.isWidgetVisible(TILE_GAME, FIRST_TILE);
    }

    /** Only one of the four is ours. The game should say which; when that one does not come along, try them all. */
    private void takeJar() {
        int known = Microbot.getVarbitValue(VarbitID.ICS_LITTLE_JAR_MULTI);
        int first = known >= 1 && known <= POTS.length ? known - 1 : 0;
        int pot = POTS[(first + pots / 2) % POTS.length];
        pots++;
        click(object(pot), null, () -> enemy() != null || jar() != null || Rs2Dialogue.isInDialogue());
        if (enemy() != null || jar() != null) {
            pots = 0;
        }
    }

    private void putBack(WorldPoint at) {
        Rs2ItemModel jar = jar();
        if (jar == null) {
            return;
        }
        WorldPoint place = placeOf(jar.getId());
        // Next to it will do if there turns out to be no standing on the spot itself
        if (!at.equals(place) && (walks++ < 3 || at.distanceTo(place) > 1)) {
            Rs2Walker.walkTo(place, 0);
            return;
        }
        Rs2Inventory.interact(jar, "Drop");
        sleepUntil(() -> jar() == null || Rs2Dialogue.isInDialogue(), 2_400);
    }

    static WorldPoint placeOf(int jar) {
        return JAR_PLACES.get(jar);
    }

    /** Protect from Melee against the mummies and swarms, but Magic while one that uses it is near. */
    public static Rs2PrayerEnum prayer() {
        return npc(12, CASTERS) != null ? Rs2PrayerEnum.PROTECT_MAGIC : Rs2PrayerEnum.PROTECT_MELEE;
    }

    private static int stage() {
        return Microbot.getVarbitValue(VarbitID.ICS_LITTLE_VAR);
    }

    private static boolean isAt(Place place) {
        WorldPoint at = Rs2Player.getWorldLocation();
        return at != null && IcthlarinPlan.placeOf(at) == place;
    }

    /** Close enough? Walks there when not. */
    private static boolean near(WorldPoint to, WorldPoint at, int distance) {
        if (at.distanceTo(to) <= distance) {
            return true;
        }
        Rs2Walker.walkTo(to, Math.max(0, distance - 1));
        return false;
    }

    private static void goThrough(WorldPoint door, WorldPoint at) {
        // The pyramid is a copy made for each player: objects in it give the copy's coordinates, we use the map's
        Rs2TileObjectModel it = Microbot.getClientThread().runOnClientThreadOptional(() ->
                Microbot.getRs2TileObjectCache().query().withIds(DOORS)
                        .where(o -> WorldPoint.fromLocalInstance(Microbot.getClient(), o.getLocalLocation()).distanceTo(door) <= 2)
                        .nearest(20)).orElse(null);
        if (it == null) {
            Rs2Walker.walkTo(IcthlarinPlan.placeOf(at) == Place.NORTH ? door.dy(1) : door.dy(-1), 0);
            return;
        }
        Place before = IcthlarinPlan.placeOf(at);
        click(it, "Open", () -> !isAt(before) || isPuzzleOpen() || Rs2Dialogue.isInDialogue());
    }

    private static Rs2NpcModel enemy() {
        Rs2NpcModel biter = npc(12, BITERS);
        return biter != null ? biter : npc(12, CASTERS);
    }

    private static Rs2NpcModel npc(int distance, int... ids) {
        return Microbot.getRs2NpcCache().query().withIds(ids).nearest(distance);
    }

    private static Rs2TileObjectModel object(int id) {
        return Microbot.getRs2TileObjectCache().query().withId(id).nearest(15);
    }

    /** Each object's actions are asked on the client thread. From here that is a wait for every object there is. */
    private static Rs2TileObjectModel altar() {
        return Microbot.getClientThread().runOnClientThreadOptional(() -> Microbot.getRs2TileObjectCache().query()
                .within(12).where(o -> o.hasAction("Pray-at")).nearest(12)).orElse(null);
    }

    private static Rs2ItemModel cat() {
        return Rs2Inventory.get(i -> ItemCollections.CATS.getItems().contains(i.getId()));
    }

    private static Rs2ItemModel jar() {
        return Rs2Inventory.get(i -> JAR_PLACES.containsKey(i.getId()));
    }

    private static boolean isFollowed() {
        return Microbot.getClientThread().runOnClientThreadOptional(() ->
                new FollowerRequirement("Cat", NpcCollections.getCats()).check(Microbot.getClient())).orElse(false);
    }

    /** People get other numbers once the plagues are over, but keep their names. */
    private static void talkTo(String name, WorldPoint where, WorldPoint at) {
        Rs2NpcModel npc = Microbot.getRs2NpcCache().query().where(n -> name.equals(n.getName())).nearest(8);
        if (npc == null) {
            Rs2Walker.walkTo(where, 2);
            return;
        }
        talkTo(npc);
    }

    private static void talkTo(Rs2NpcModel npc) {
        if (npc != null) {
            npc.click("Talk-to");
            sleepUntil(Rs2Dialogue::isInDialogue, 5_000);
        }
    }

    private static void click(Rs2TileObjectModel object, String action, BooleanSupplier done) {
        if (object == null) {
            return;
        }
        if (action != null && object.hasAction(action)) {
            object.click(action);
        } else {
            object.click();
        }
        sleepUntil(done, 5_000);
    }

    private static void useOn(int item, Rs2TileObjectModel object) {
        if (object == null) {
            return;
        }
        Rs2Inventory.use(item);
        if (sleepUntil(Rs2Inventory::isItemSelected, 1_000)) {
            object.click();
            sleepUntil(() -> !Rs2Inventory.hasItem(item) || Rs2Dialogue.isInDialogue(), 5_000);
        }
    }
}
