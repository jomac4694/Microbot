package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import net.runelite.api.coords.WorldPoint;

/**
 * What to do next in Icthlarin's Little Helper, worked out from what the game shows right now, so that the quest can be
 * picked up anywhere. Steps are from the wiki, the quest's counter from Quest Helper, the rooms from the walker's map.
 */
final class IcthlarinPlan {
    static final int DONE = 26;
    static final int COLUMNS = 5;
    static final int ROWS = 4;
    /** Jumping the pit takes a fifth of all run energy, and the way there uses some as well. */
    static final int JUMP_ENERGY = 20;
    static final int START_ENERGY = 45;

    /** The pyramid: SOUTH of the pit are the traps and mummies, NORTH of it a corridor to the two rooms. */
    enum Place { ELSEWHERE, CITY, SOUTH, NORTH, WEST_ROOM, EAST_ROOM }

    enum Act {
        MISSING_KIT, DROP_CAT, TALK_TO_WANDERER, ENTER_ROCK, TOUCH_DOOR, OPEN_PYRAMID, REST, JUMP, JUMP_BACK, OPEN_WEST,
        OPEN_EAST, TURN_TILE, LEAVE_ROOM, LEAVE_PYRAMID, TALK_TO_SPHINX, TALK_TO_HIGH_PRIEST, TAKE_JAR, FIGHT, DROP_JAR,
        PRAY, TALK_TO_CARPENTER, TALK_TO_EMBALMER, BUY_LINEN, FILL_BUCKET, USE_SUNTRAP, HIDE_SYMBOL, TALK_IN_PYRAMID, NOTHING
    }

    static class View {
        int stage, energy;
        Place place = Place.ELSEWHERE;
        boolean hasCat, followed, nearWanderer, hasTinderbox, hasWaterskin, hasLogs, hasSap, hasSalt, hasBucket, hasSaltwater,
                hasLinen, hasJar, hasHolySymbol, hasUnholySymbol, puzzleOpen, enemy, highPriestInside, lowPrayer, altar,
                metEmbalmer, gaveSap, gaveSalt, gaveLinen, gaveLogs;
    }

    private IcthlarinPlan() {
    }

    static Place placeOf(WorldPoint at) {
        int x = at.getX();
        int y = at.getY();
        if (x >= 3262 && x <= 3322 && y >= 2751 && y <= 2809) {
            return Place.CITY;
        }
        if (x < 3273 || x > 3311 || y < 9169 || y > 9205) {
            return Place.ELSEWHERE;
        }
        if (y >= 9192 && y <= 9199) { // up to and including the tile where the door lets you in
            if (x <= 3288) {
                return Place.WEST_ROOM;
            }
            if (x >= 3300) {
                return Place.EAST_ROOM;
            }
        }
        return y <= 9194 ? Place.SOUTH : Place.NORTH;
    }

    static Act next(View v) {
        if (v.stage >= DONE) {
            return Act.NOTHING;
        }
        if (v.puzzleOpen) {
            return Act.TURN_TILE;
        }
        if (v.stage < 2) {
            return start(v);
        }
        if (v.place == Place.ELSEWHERE) {
            return Act.ENTER_ROCK;
        }
        if (v.enemy) {
            return Act.FIGHT;
        }
        if (v.place == Place.CITY && v.hasCat && !v.followed) {
            return Act.DROP_CAT; // the Sphinx and the pyramid ask for a cat that follows
        }
        if (v.stage < 5) {
            return v.place == Place.CITY ? rested(v, Act.TOUCH_DOOR) : toWestRoom(v, Act.LEAVE_ROOM);
        }
        if (v.stage == 5) {
            return inCity(v, Act.TALK_TO_SPHINX);
        }
        if (v.stage == 6) {
            return inCity(v, Act.TALK_TO_HIGH_PRIEST);
        }
        if (v.stage < 12) { // fetch the jar, as it once went
            boolean got = v.hasJar && (v.place == Place.WEST_ROOM || v.place == Place.NORTH);
            return got ? outOfPyramid(v) : toWestRoom(v, Act.TAKE_JAR);
        }
        if (v.stage < 14) { // and put it back
            return toWestRoom(v, v.hasJar ? Act.DROP_JAR : Act.LEAVE_ROOM);
        }
        if (v.stage == 14) {
            return inCity(v, Act.TALK_TO_HIGH_PRIEST);
        }
        if (v.stage == 15) {
            return inCity(v, prepareCeremony(v));
        }
        if (v.stage == 16 && v.place == Place.CITY && !v.hasHolySymbol && !v.hasUnholySymbol) {
            return Act.TALK_TO_CARPENTER; // he has another
        }
        if (v.stage < 19) {
            return toEastRoom(v, v.stage == 17 && v.hasUnholySymbol ? Act.HIDE_SYMBOL : Act.LEAVE_ROOM);
        }
        if (v.stage < 24) { // the priest recovers when the fight takes long: then go out and in again
            return toEastRoom(v, v.highPriestInside ? Act.TALK_IN_PYRAMID : Act.LEAVE_ROOM);
        }
        if (v.stage == 24) {
            return v.place == Place.CITY ? Act.OPEN_PYRAMID : outOfPyramid(v);
        }
        return inCity(v, Act.TALK_TO_HIGH_PRIEST);
    }

    /** There is no bank until the quest is nearly over, so it does not begin without everything. */
    private static Act start(View v) {
        if (!v.hasCat || !v.hasTinderbox || !v.hasWaterskin
                || !v.hasLogs || !v.hasSap || !v.hasSalt && !v.hasBucket) {
            return Act.MISSING_KIT;
        }
        return v.stage == 0 && v.nearWanderer && !v.followed ? Act.DROP_CAT : Act.TALK_TO_WANDERER;
    }

    /** The carpenter needs time, which is over at once when the embalmer has everything. So he goes first and last. */
    private static Act prepareCeremony(View v) {
        if (v.lowPrayer && v.altar) {
            return Act.PRAY;
        }
        if (!v.gaveLogs) {
            return Act.TALK_TO_CARPENTER;
        }
        if (v.gaveSap && v.gaveSalt && v.gaveLinen) {
            return Act.TALK_TO_CARPENTER;
        }
        if (!v.metEmbalmer) {
            return Act.TALK_TO_EMBALMER; // before that the merchant sells no linen
        }
        if (!v.gaveSalt && !v.hasSalt) {
            return v.hasSaltwater ? Act.USE_SUNTRAP : Act.FILL_BUCKET;
        }
        return v.gaveLinen || v.hasLinen ? Act.TALK_TO_EMBALMER : Act.BUY_LINEN;
    }

    private static Act toWestRoom(View v, Act there) {
        return inRoom(v, Place.WEST_ROOM, Act.OPEN_WEST, there);
    }

    private static Act toEastRoom(View v, Act there) {
        return inRoom(v, Place.EAST_ROOM, Act.OPEN_EAST, there);
    }

    private static Act inRoom(View v, Place room, Act door, Act there) {
        if (v.place == room) {
            return there;
        }
        switch (v.place) {
            case CITY: return rested(v, Act.OPEN_PYRAMID);
            case SOUTH: return v.energy < JUMP_ENERGY ? Act.REST : Act.JUMP;
            case NORTH: return door;
            default: return Act.LEAVE_ROOM;
        }
    }

    private static Act rested(View v, Act act) {
        return v.energy < START_ENERGY ? Act.REST : act;
    }

    private static Act inCity(View v, Act act) {
        return v.place == Place.CITY ? act : outOfPyramid(v);
    }

    private static Act outOfPyramid(View v) {
        switch (v.place) {
            case SOUTH: return Act.LEAVE_PYRAMID;
            case NORTH: return v.energy < JUMP_ENERGY ? Act.REST : Act.JUMP_BACK;
            default: return Act.LEAVE_ROOM;
        }
    }

    private static final String RIDDLE = "9.";
    private static final String SURE = "Totally positive.";
    private static final List<String> ANSWERS = List.of("Yes. I have them all here.", "Yes.",
            "Why? What's your problem with it?", "Ok I'll get your supplies.", "I need help.", "Okay, that sounds fair.",
            RIDDLE, SURE, "Sure, no problem.", "Alright, I'll get the wood for you.",
            "I'll go speak with the High Priest.", "I'd better get going.", "Okay, I'll get going.",
            "This is all very interesting, but I've got to get going.");

    /** Between two messages there is no window for a moment. What was answered before still counts then. */
    static boolean isOver(long talked, long now) {
        return now - talked > 3_000;
    }

    /** The answer that moves the quest on, each once per conversation. Null when it knows none. */
    static String answer(Collection<String> options, Set<String> given) {
        return ANSWERS.stream().filter(a -> options.contains(a) && !given.contains(a))
                .filter(a -> !a.equals(SURE) || given.contains(RIDDLE)) // a wrong answer costs the cat
                .findFirst().orElse(null);
    }

    /** The fewest tiles to click, one bit each, so that none is left to turn. -1 when that can't be done. */
    static int solve(int tiles) {
        int state = tiles;
        int clicked = 0;
        int best = tiles == 0 ? 0 : -1;
        for (int n = 1; n < 1 << ROWS * COLUMNS; n++) {
            int tile = Integer.numberOfTrailingZeros(n); // one click differs from the set tried before
            state ^= turnedBy(tile);
            clicked ^= 1 << tile;
            if (state == 0 && (best < 0 || Integer.bitCount(clicked) < Integer.bitCount(best))) {
                best = clicked;
            }
        }
        return best;
    }

    /** A click turns the tile and all those around it. */
    static int turnedBy(int tile) {
        int turned = 0;
        for (int i = 0; i < ROWS * COLUMNS; i++) {
            if (Math.abs(i / COLUMNS - tile / COLUMNS) <= 1 && Math.abs(i % COLUMNS - tile % COLUMNS) <= 1) {
                turned |= 1 << i;
            }
        }
        return turned;
    }
}
