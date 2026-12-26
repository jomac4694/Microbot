package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.questhelper.logic.IcthlarinPlan.Act;
import net.runelite.client.plugins.microbot.questhelper.logic.IcthlarinPlan.Place;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class IcthlarinPlanTest {
    /** The quest as the wiki tells it. Clicks miss, jumps fail, traps throw back, and the player logs out now and then. */
    private static class Game extends IcthlarinPlan.View {
        final Random luck;
        final Set<Act> done = new HashSet<>();
        boolean guardianDead, westSolved, carpenterReady;
        int tiles;

        Game(long seed) {
            luck = new Random(seed);
            hasCat = hasTinderbox = hasWaterskin = hasLogs = hasSap = true;
            hasSalt = seed % 2 == 0; // else salt water and the suntrap
            hasBucket = !hasSalt;
            energy = 100;
        }

        void must(boolean ok, Act act) {
            assertTrue(act + " at stage " + stage + " in " + place, ok);
        }

        void wakeOutside(int next) {
            place = Place.CITY;
            stage = next;
        }

        void play(Act act) {
            energy = Math.min(100, energy + 1);
            int chance = luck.nextInt(100);
            if (chance < 15) {
                return; // the click missed
            }
            if (chance < 18 && place != Place.ELSEWHERE && place != Place.CITY) {
                puzzleOpen = false; // logged out: back outside the pyramid
                enemy = false;
                highPriestInside = false;
                place = Place.CITY;
                return;
            }
            done.add(act);
            switch (act) {
                case DROP_CAT: must(nearWanderer || place == Place.CITY, act); followed = true; break;
                case TALK_TO_WANDERER:
                    if (!nearWanderer) { nearWanderer = true; break; }
                    if (stage == 0) { must(followed, act); followed = false; stage = 1; }
                    else { must(hasTinderbox && hasWaterskin, act); hasTinderbox = hasWaterskin = false; hasJar = true; wakeOutside(3); }
                    break;
                case TOUCH_DOOR: must(place == Place.CITY && stage < 5, act); energy -= 20; place = Place.SOUTH; hasJar = false; break;
                case OPEN_PYRAMID: must(place == Place.CITY && followed && stage >= 7, act); energy -= 20;
                    if (stage < 14) { hasJar = true; }
                    place = Place.SOUTH; if (stage == 24) { wakeOutside(25); } break;
                case REST: energy = Math.min(100, energy + 15); break;
                case JUMP: must(place == Place.SOUTH && energy >= 20, act); energy -= 20;
                    if (luck.nextInt(10) == 0) { break; }
                    place = Place.NORTH;
                    if (stage >= 7 && stage < 12 && !guardianDead) { hasJar = false; }
                    if (stage == 16) { stage = 17; hasHolySymbol = false; hasUnholySymbol = true; }
                    break;
                case JUMP_BACK: must(place == Place.NORTH && energy >= 20, act); energy -= 20; place = Place.SOUTH;
                    if (stage == 11 && hasJar) { stage = 12; } break;
                case OPEN_WEST: must(place == Place.NORTH, act);
                    if (stage < 5 || stage >= 12 && !westSolved) {
                        puzzleOpen = true;
                        for (int i = 0; i < 20; i++) { tiles ^= luck.nextBoolean() ? IcthlarinPlan.turnedBy(i) : 0; }
                    } else { place = Place.WEST_ROOM; } break;
                case TURN_TILE: must(puzzleOpen, act);
                    int clicks = IcthlarinPlan.solve(tiles);
                    if (clicks != 0) { tiles ^= IcthlarinPlan.turnedBy(Integer.numberOfTrailingZeros(clicks)); }
                    if (tiles == 0) { puzzleOpen = false; if (stage < 5) { wakeOutside(5); hasJar = true; } else { westSolved = true; place = Place.WEST_ROOM; } }
                    break;
                case TALK_TO_SPHINX: must(place == Place.CITY && followed, act); stage = 6; break;
                case TALK_TO_HIGH_PRIEST: must(place == Place.CITY, act); stage = stage == 6 ? 7 : stage == 14 ? 15 : IcthlarinPlan.DONE; break;
                case TAKE_JAR: must(place == Place.WEST_ROOM && !enemy, act);
                    if (guardianDead) { hasJar = true; } else if (luck.nextInt(3) == 0) { enemy = true; stage = 10; } break;
                case FIGHT: must(enemy, act);
                    if (luck.nextInt(5) == 0) {
                        enemy = false;
                        if (stage < 12) { guardianDead = true; stage = 11; } else { highPriestInside = true; stage = 22; }
                    } else if (stage >= 19 && luck.nextInt(20) == 0) { enemy = false; } // he recovered
                    break;
                case DROP_JAR: must(place == Place.WEST_ROOM && hasJar && westSolved, act); hasJar = false; stage = 14; break;
                case LEAVE_ROOM: must(place == Place.WEST_ROOM || place == Place.EAST_ROOM, act);
                    if (stage == 24) { wakeOutside(25); break; }
                    place = Place.NORTH; if (stage == 18) { stage = 19; place = Place.SOUTH; } break;
                case LEAVE_PYRAMID: must(place == Place.SOUTH, act); place = Place.CITY; break;
                case PRAY: must(altar, act); lowPrayer = false; break;
                case TALK_TO_CARPENTER: must(place == Place.CITY, act);
                    if (!gaveLogs) { must(hasLogs, act); gaveLogs = true; hasLogs = false; }
                    else if (gaveSap && gaveSalt && gaveLinen) { hasHolySymbol = true; stage = 16; } break;
                case TALK_TO_EMBALMER: must(place == Place.CITY, act);
                    if (!metEmbalmer) { metEmbalmer = true; }
                    if (hasSap) { hasSap = false; gaveSap = true; }
                    if (hasSalt) { hasSalt = false; gaveSalt = true; }
                    if (hasLinen) { hasLinen = false; gaveLinen = true; } break;
                case BUY_LINEN: must(metEmbalmer, act); hasLinen = true; break;
                case FILL_BUCKET: must(hasBucket, act); hasBucket = false; hasSaltwater = true; break;
                case USE_SUNTRAP: must(hasSaltwater, act); hasSaltwater = false; hasSalt = true; break;
                case OPEN_EAST: must(place == Place.NORTH, act); place = Place.EAST_ROOM;
                    if (stage >= 19 && stage < 22) { enemy = true; } highPriestInside = stage == 22; break;
                case HIDE_SYMBOL: must(place == Place.EAST_ROOM && hasUnholySymbol, act); hasUnholySymbol = false; stage = 18; break;
                case TALK_IN_PYRAMID: must(highPriestInside, act); highPriestInside = false; stage = 24; break;
                default: throw new AssertionError("nothing to do: " + act + " at stage " + stage + " in " + place);
            }
            lowPrayer |= stage == 14;
            altar = place == Place.CITY;
        }
    }

    @Test
    public void finishesWhateverGoesWrong() {
        int longest = 0;
        Set<Act> used = new HashSet<>();
        for (int seed = 0; seed < 300; seed++) {
            Game game = new Game(seed);
            int acts = 0;
            while (game.stage < IcthlarinPlan.DONE) {
                assertTrue("seed " + seed + " hangs at stage " + game.stage + ": " + IcthlarinPlan.next(game), acts++ < 900);
                game.play(IcthlarinPlan.next(game));
            }
            longest = Math.max(longest, acts);
            used.addAll(game.done);
        }
        Set<Act> unused = new HashSet<>(List.of(Act.values()));
        unused.removeAll(used);
        System.out.println("ICTHLARIN longest run: " + longest + " actions");
        assertEquals(Set.of(Act.MISSING_KIT, Act.NOTHING, Act.ENTER_ROCK), unused);
    }

    @Test
    public void doesNotBeginWithoutEverything() {
        IcthlarinPlan.View v = new Game(1);
        v.hasCat = false;
        assertEquals(Act.MISSING_KIT, IcthlarinPlan.next(v));
        v.stage = 9; // died on the way
        assertEquals(Act.ENTER_ROCK, IcthlarinPlan.next(v));
    }

    @Test
    public void neverGuessesWithTheCatAtStake() {
        Set<String> given = new HashSet<>();
        assertEquals("9.", IcthlarinPlan.answer(List.of("7.", "9.", "12.", "14.", "I don't know."), given));
        List<String> sure = List.of("Totally positive.", "I don't know. I don't want to risk my cat.");
        assertNull(IcthlarinPlan.answer(sure, given));
        given.add("9.");
        assertEquals("Totally positive.", IcthlarinPlan.answer(sure, given));
        assertNull(IcthlarinPlan.answer(List.of("Something new"), given));
    }

    @Test
    public void knowsTheRooms() {
        assertEquals(Place.CITY, IcthlarinPlan.placeOf(new WorldPoint(3295, 2780, 0)));
        assertEquals(Place.ELSEWHERE, IcthlarinPlan.placeOf(new WorldPoint(3316, 2849, 0)));
        assertEquals(Place.SOUTH, IcthlarinPlan.placeOf(new WorldPoint(3277, 9171, 0)));
        assertEquals(Place.SOUTH, IcthlarinPlan.placeOf(new WorldPoint(3292, 9193, 0)));
        assertEquals(Place.NORTH, IcthlarinPlan.placeOf(new WorldPoint(3292, 9197, 0)));
        assertEquals(Place.NORTH, IcthlarinPlan.placeOf(new WorldPoint(3280, 9200, 0)));
        assertEquals(Place.WEST_ROOM, IcthlarinPlan.placeOf(new WorldPoint(3280, 9198, 0)));
        assertEquals(Place.EAST_ROOM, IcthlarinPlan.placeOf(new WorldPoint(3306, 9196, 0)));
        assertEquals("just inside the door", Place.EAST_ROOM, IcthlarinPlan.placeOf(new WorldPoint(3306, 9199, 0)));
        assertEquals(Place.WEST_ROOM, IcthlarinPlan.placeOf(new WorldPoint(3280, 9199, 0)));
        assertEquals("just outside", Place.NORTH, IcthlarinPlan.placeOf(new WorldPoint(3306, 9200, 0)));
    }

    @Test
    public void aGapBetweenTwoMessagesIsNoNewConversation() {
        assertFalse(IcthlarinPlan.isOver(10_000, 11_200));
        assertTrue(IcthlarinPlan.isOver(10_000, 13_100));
    }
}
