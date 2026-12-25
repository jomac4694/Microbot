package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.questhelper.logic.NatureSpiritPlan.Act;
import net.runelite.client.plugins.microbot.questhelper.logic.NatureSpiritPlan.Place;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.CollisionMap;
import net.runelite.client.plugins.microbot.shortestpath.pathfinder.SplitFlagMap;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class NatureSpiritPlanTest {
    /** The quest as the wiki tells it. Clicks can miss, ghasts rot the fungus, and the script can be restarted. */
    private static class Game extends NatureSpiritPlan.View {
        final Random luck;
        boolean brownTaken, greyTaken;
        int charges, kills;

        Game(long seed) {
            luck = new Random(seed);
            hasAmulet = hasSickle = true;
            freeSlots = 8;
        }

        void must(boolean ok, Act act) {
            assertTrue(act + " at stage " + stage + " in " + place, ok);
        }

        void play(Act act) {
            if (luck.nextInt(100) < 15) {
                return; // the click missed
            }
            if (luck.nextInt(100) < 5) {
                brown = grey = null; // restarted
                filliman = false;
                return;
            }
            if (place == Place.SWAMP && hasFungus && luck.nextInt(100) < 20) {
                hasFungus = false;
                return;
            }
            boolean island = place == Place.ISLAND;
            switch (act) {
                case WEAR_AMULET: wearsAmulet = true; break;
                case MAKE_ROOM: freeSlots += junk; junk = 0; break;
                case TALK_TO_DREZEL:
                    place = Place.UNDERGROUND;
                    if (stage == 0) { stage = 1; junk = 6; freeSlots -= 6; } else { stage = 40; }
                    break;
                case GO_TO_ISLAND: must(place != Place.GROTTO, act); place = Place.ISLAND; break;
                case GO_TO_SWAMP: must(place != Place.GROTTO, act); place = Place.SWAMP; filliman = false; break;
                case SUMMON: must(island && stage < 60, act); filliman = true; stage = Math.max(stage, 10); onOrange = false; break;
                case TALK_TO_FILLIMAN:
                    must(filliman, act);
                    if (stage < 20) { stage = 20; }
                    else if (stage >= 40 && stage < 60) { must(brownTaken && greyTaken && onOrange, act); stage = 60; filliman = false; }
                    else if (stage == 60) { spirit = true; filliman = false; stage = 65; }
                    break;
                case TAKE_BOWL: must(island, act); mirrorOnGround = true; break;
                case TAKE_MIRROR: must(mirrorOnGround, act); hasMirror = true; mirrorOnGround = false; break;
                case SHOW_MIRROR: must(filliman && hasMirror, act); hasMirror = false; stage = 25; break;
                case SEARCH_TREE: must(island, act); hasJournal = true; break;
                case GIVE_JOURNAL: must(filliman && hasJournal, act); hasJournal = false; hasSpell = true; stage = 35; break;
                case CAST_SPELL: must(place == Place.SWAMP && hasSpell && stage >= 40, act);
                    hasSpell = false; hasUsedSpell = true; pickable = true; break;
                case PICK: must(pickable && place == Place.SWAMP, act); pickable = false;
                    if (stage < 60) { hasFungus = true; } else { bounty++; pickable = luck.nextBoolean(); } break;
                case PLACE_FUNGUS: must(island && hasFungus, act); hasFungus = false; brownTaken = true; brown = true; break;
                case PLACE_SPELL: must(island && (hasSpell || hasUsedSpell), act);
                    if (hasUsedSpell) { hasUsedSpell = false; } else { hasSpell = false; }
                    greyTaken = true; grey = true; break;
                case LOOK_AT_BROWN: must(island, act); brown = brownTaken; break;
                case LOOK_AT_GREY: must(island, act); grey = greyTaken; break;
                case ASK_FOR_SPELL: must(filliman, act); hasSpell = true; break;
                case STAND_ON_ORANGE: must(island, act); onOrange = true; break;
                case ENTER_GROTTO: must(island && stage >= 60, act); place = Place.GROTTO; break;
                case LEAVE_GROTTO: must(place == Place.GROTTO, act); place = Place.ISLAND; filliman = spirit = false; break;
                case SEARCH_ALTAR: must(place == Place.GROTTO, act); if (stage < 65) { filliman = true; } else { spirit = true; } break;
                case TALK_TO_SPIRIT: must(spirit, act);
                    if (stage < 75) { hasSickle = false; hasBlessedSickle = hasPouch = true; stage = 75; }
                    else { must(stage >= 105, act); stage = 110; } break;
                case USE_SICKLE: must(place == Place.SWAMP && hasBlessedSickle, act); pickable = luck.nextInt(3) > 0; break;
                case FILL_POUCH: must(bounty >= 3, act); charges += bounty; bounty = 0; break;
                case FIND_GHAST: must(place == Place.SWAMP, act); hiddenGhast = luck.nextBoolean(); break;
                case REVEAL_GHAST: must(charges > 0 && hiddenGhast, act); charges--; hiddenGhast = false; visibleGhast = true; break;
                case ATTACK_GHAST: must(visibleGhast, act);
                    if (luck.nextInt(4) == 0) { visibleGhast = false; if (++kills == 3) { stage = 105; } } break;
                default: throw new AssertionError("nothing to do: " + act + " at stage " + stage);
            }
            pouchFilled = charges > 0;
        }
    }

    @Test
    public void finishesWhateverGoesWrong() {
        int longest = 0;
        for (int seed = 0; seed < 2_000; seed++) {
            Game game = new Game(seed);
            int acts = 0;
            while (game.stage < NatureSpiritPlan.DONE) {
                assertTrue("seed " + seed + " hangs at stage " + game.stage + ": " + NatureSpiritPlan.next(game), acts++ < 600);
                game.play(NatureSpiritPlan.next(game));
            }
            longest = Math.max(longest, acts);
        }
        System.out.println("NATURE longest run: " + longest + " actions");
    }

    @Test
    public void leavesFetchingTheKitToQuestHelper() {
        NatureSpiritPlan.View v = new NatureSpiritPlan.View();
        assertEquals(Act.GET_KIT, NatureSpiritPlan.next(v));
        v.wearsAmulet = true;
        assertEquals(Act.GET_KIT, NatureSpiritPlan.next(v));
    }

    @Test
    public void answersOnceAndThenLeaves() {
        Set<String> given = new HashSet<>();
        List<String> ghost = List.of("I'm wearing an amulet of ghost speak!", "How long have you been a ghost?",
                "What's it like being a ghost?", "Ok, thanks.");
        assertEquals("How long have you been a ghost?", NatureSpiritPlan.answer(Act.TALK_TO_FILLIMAN, ghost, given));
        given.add("How long have you been a ghost?");
        assertEquals("Ok, thanks.", NatureSpiritPlan.answer(Act.TALK_TO_FILLIMAN, ghost, given));
        List<String> puzzle = List.of("What are the things that are needed?", "I think I've solved the puzzle!",
                "Could I have another bloom scroll please?", "Ok, thanks.");
        assertEquals("Could I have another bloom scroll please?", NatureSpiritPlan.answer(Act.ASK_FOR_SPELL, puzzle, given));
        assertEquals("I think I've solved the puzzle!", NatureSpiritPlan.answer(Act.TALK_TO_FILLIMAN, puzzle, given));
        assertNull(NatureSpiritPlan.answer(Act.SUMMON, List.of("Something new"), given));
    }

    @Test
    public void standsWhereTheMostGrows() {
        WorldPoint a = new WorldPoint(3420, 3400, 0);
        List<WorldPoint> logs = List.of(a.dx(1), a.dx(-1), a.dx(9).dy(1));
        assertEquals(a, NatureSpiritPlan.bestSpot(logs, Map.of(a, 6, a.dx(9), 1)));
        assertNull(NatureSpiritPlan.bestSpot(List.of(), Map.of(a, 0)));
    }

    /** On Microbot's own map: the walk from the gate to the bridge, and an island that only the bridge leads to. */
    @Test
    public void thePlacesAreWhereTheMapHasThem() {
        CollisionMap map = new CollisionMap(SplitFlagMap.fromResources());
        Set<WorldPoint> swamp = onFoot(map, NatureSpiritPlan.GATE.dy(-2));
        Set<WorldPoint> island = onFoot(map, NatureSpiritPlan.CAMP);
        System.out.println("NATURE swamp " + swamp.size() + " island " + island.size() + " x "
                + island.stream().mapToInt(WorldPoint::getX).min().getAsInt() + "-" + island.stream().mapToInt(WorldPoint::getX).max().getAsInt()
                + " y " + island.stream().mapToInt(WorldPoint::getY).min().getAsInt() + "-" + island.stream().mapToInt(WorldPoint::getY).max().getAsInt());
        assertTrue(swamp.contains(NatureSpiritPlan.BRIDGE));
        assertFalse(swamp.contains(NatureSpiritPlan.CAMP));
        for (WorldPoint p : island) {
            assertEquals(p.toString(), Place.ISLAND, NatureSpiritPlan.placeOf(p));
        }
        for (WorldPoint p : swamp) {
            assertEquals(p.toString(), Place.SWAMP, NatureSpiritPlan.placeOf(p));
        }
    }

    private static Set<WorldPoint> onFoot(CollisionMap map, WorldPoint start) {
        Set<WorldPoint> seen = new HashSet<>(Set.of(start));
        java.util.ArrayDeque<WorldPoint> queue = new java.util.ArrayDeque<>(seen);
        while (!queue.isEmpty()) {
            WorldPoint at = queue.poll();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    WorldPoint to = at.dx(dx).dy(dy);
                    if (to.getX() > 3400 && to.getX() < 3500 && to.getY() > 3322 && to.getY() < 3458
                            && !seen.contains(to) && map.canStep(at.getX(), at.getY(), 0, dx, dy)) {
                        seen.add(to);
                        queue.add(to);
                    }
                }
            }
        }
        return seen;
    }

    @Test
    public void staysToTalkAfterDrezelsFarewell() {
        org.junit.Assert.assertEquals("Is there anything else I can do to help you out?",
                NatureSpiritPlan.answer(NatureSpiritPlan.Act.TALK_TO_DREZEL, java.util.List.of(
                        "Is there anything else I can do to help you out?", "And you. See you later."),
                        new java.util.HashSet<>()));
    }
}
