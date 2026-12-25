package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import net.runelite.api.coords.WorldPoint;

/**
 * What to do next in Nature Spirit, worked out from what the game shows right now. It remembers nothing itself, so the
 * quest can be picked up anywhere. Steps are from the wiki, places and the quest's counter from Quest Helper.
 */
final class NatureSpiritPlan {
    static final int DONE = 110;
    static final WorldPoint GATE = new WorldPoint(3444, 3459, 0);
    static final WorldPoint BRIDGE = new WorldPoint(3440, 3328, 0);
    static final WorldPoint CAMP = new WorldPoint(3440, 3335, 0);
    /** Natural things in the pouch at a time; the first fill has to be three. */
    static final int BOUNTY = 3;

    enum Place { ELSEWHERE, UNDERGROUND, SWAMP, ISLAND, GROTTO }

    enum Act {
        GET_KIT, WEAR_AMULET, MAKE_ROOM, TALK_TO_DREZEL, GO_TO_ISLAND, GO_TO_SWAMP, SUMMON, TALK_TO_FILLIMAN, TAKE_BOWL,
        TAKE_MIRROR, SHOW_MIRROR, SEARCH_TREE, GIVE_JOURNAL, CAST_SPELL, PICK, LOOK_AT_BROWN, LOOK_AT_GREY, PLACE_FUNGUS,
        PLACE_SPELL, STAND_ON_ORANGE, ASK_FOR_SPELL, ENTER_GROTTO, LEAVE_GROTTO, SEARCH_ALTAR, TALK_TO_SPIRIT,
        USE_SICKLE, FILL_POUCH, REVEAL_GHAST, ATTACK_GHAST, FIND_GHAST, NOTHING
    }

    static class View {
        int stage;
        Place place = Place.ELSEWHERE;
        boolean wearsAmulet, hasAmulet, hasSickle, hasBlessedSickle, hasMirror, hasJournal, hasSpell, hasUsedSpell, hasFungus,
                hasPouch, pouchFilled, filliman, spirit, mirrorOnGround, pickable, onOrange, hiddenGhast, visibleGhast;
        int bounty, freeSlots, junk;
        /** Has the stone taken what it needs? Null while that is not known. */
        Boolean brown, grey;
    }

    private NatureSpiritPlan() {
    }

    static Place placeOf(WorldPoint at) {
        int x = at.getX();
        int y = at.getY();
        if (y >= 9725 && y <= 9755 && x >= 3430 && x <= 3455) {
            return Place.GROTTO;
        }
        if (y >= 9870 && y <= 9910 && x >= 3400 && x <= 3445) {
            return Place.UNDERGROUND;
        }
        if (y > 3457 || y < 3320 || x < 3400 || x > 3520) {
            return Place.ELSEWHERE;
        }
        return y >= 3331 && y <= 3345 && x >= 3434 && x <= 3446 ? Place.ISLAND : Place.SWAMP;
    }

    static Act next(View v) {
        if (v.stage >= DONE) {
            return Act.NOTHING;
        }
        if (!v.wearsAmulet) {
            return v.hasAmulet ? Act.WEAR_AMULET : Act.GET_KIT;
        }
        if (v.stage < 70 && !v.hasSickle && !v.hasBlessedSickle) {
            return Act.GET_KIT;
        }
        if (v.freeSlots < BOUNTY && v.junk > 0) {
            return Act.MAKE_ROOM;
        }
        if (v.stage == 0 || v.stage >= 35 && v.stage < 40) {
            return v.place == Place.GROTTO ? Act.LEAVE_GROTTO : Act.TALK_TO_DREZEL;
        }
        if (v.stage < 10) {
            return onIsland(v, Act.SUMMON);
        }
        if (v.stage < 20) {
            return withFilliman(v, Act.TALK_TO_FILLIMAN);
        }
        if (v.stage < 25) {
            return v.hasMirror ? withFilliman(v, Act.SHOW_MIRROR)
                    : onIsland(v, v.mirrorOnGround ? Act.TAKE_MIRROR : Act.TAKE_BOWL);
        }
        if (v.stage < 30) {
            return v.hasJournal ? withFilliman(v, Act.GIVE_JOURNAL) : onIsland(v, Act.SEARCH_TREE);
        }
        if (v.stage < 35) {
            return withFilliman(v, v.hasJournal ? Act.GIVE_JOURNAL : Act.TALK_TO_FILLIMAN);
        }
        if (v.stage < 60) {
            return solvePuzzle(v);
        }
        if (v.stage < 75 || v.stage >= 105) {
            return inGrotto(v);
        }
        return killGhasts(v);
    }

    private static Act solvePuzzle(View v) {
        boolean brown = Boolean.TRUE.equals(v.brown);
        boolean grey = Boolean.TRUE.equals(v.grey);
        if (brown && grey) {
            return withFilliman(v, v.onOrange ? Act.TALK_TO_FILLIMAN : Act.STAND_ON_ORANGE);
        }
        if (!brown && !v.hasFungus && v.pickable && v.place == Place.SWAMP) {
            return Act.PICK; // before anything else: a ghast may rot it, and the log withers
        }
        if (!brown && v.hasFungus) {
            return onIsland(v, Act.PLACE_FUNGUS);
        }
        if (!grey && v.hasUsedSpell) {
            return onIsland(v, Act.PLACE_SPELL);
        }
        if (!brown) {
            if (v.hasSpell) {
                return inSwamp(v, Act.CAST_SPELL);
            }
            return v.brown == null ? onIsland(v, Act.LOOK_AT_BROWN) : withFilliman(v, Act.ASK_FOR_SPELL);
        }
        if (v.hasSpell) {
            return onIsland(v, Act.PLACE_SPELL); // the stone takes an unused one too
        }
        return v.grey == null ? onIsland(v, Act.LOOK_AT_GREY) : withFilliman(v, Act.ASK_FOR_SPELL);
    }

    private static Act inGrotto(View v) {
        if (v.place != Place.GROTTO) {
            return onIsland(v, Act.ENTER_GROTTO);
        }
        return v.spirit ? Act.TALK_TO_SPIRIT : v.filliman ? Act.TALK_TO_FILLIMAN : Act.SEARCH_ALTAR;
    }

    private static Act killGhasts(View v) {
        if (!v.hasPouch || !v.hasBlessedSickle) {
            return inGrotto(v); // the spirit hands out new ones
        }
        if (v.visibleGhast) {
            return Act.ATTACK_GHAST;
        }
        if (v.pouchFilled) {
            return inSwamp(v, v.hiddenGhast ? Act.REVEAL_GHAST : Act.FIND_GHAST);
        }
        if (v.bounty >= BOUNTY) {
            return Act.FILL_POUCH;
        }
        return inSwamp(v, v.pickable ? Act.PICK : Act.USE_SICKLE);
    }

    private static Act withFilliman(View v, Act act) {
        return onIsland(v, v.filliman ? act : Act.SUMMON);
    }

    private static Act onIsland(View v, Act act) {
        return v.place == Place.ISLAND ? act : v.place == Place.GROTTO ? Act.LEAVE_GROTTO : Act.GO_TO_ISLAND;
    }

    private static Act inSwamp(View v, Act act) {
        return v.place == Place.SWAMP ? act : v.place == Place.GROTTO ? Act.LEAVE_GROTTO : Act.GO_TO_SWAMP;
    }

    private static final List<String> ANSWERS = List.of("Is there anything else I can do to help you out?",
            "Well, what is it, I may be able to help?", "Yes.",
            "I'd better get going.", "How long have you been a ghost?", "How can I help?", "I think I've solved the puzzle!");
    private static final String NEW_SPELL = "Could I have another bloom scroll please?";
    private static final String LEAVE = "Ok, thanks.";

    /** The answer that moves the quest on, each one once per conversation; otherwise the one that ends it. */
    static String answer(Act act, Collection<String> options, Set<String> given) {
        if (act == Act.ASK_FOR_SPELL && options.contains(NEW_SPELL) && !given.contains(NEW_SPELL)) {
            return NEW_SPELL;
        }
        for (String a : ANSWERS) {
            boolean puzzle = a.contains("puzzle");
            if (options.contains(a) && !given.contains(a) && (!puzzle || act == Act.TALK_TO_FILLIMAN)) {
                return a;
            }
        }
        return options.stream().filter(o -> o.replace(",", "").equals(LEAVE.replace(",", ""))).findFirst().orElse(null);
    }

    /** Bloom reaches the tiles around the player: the spot with the most around it, and of those the nearest. */
    static WorldPoint bestSpot(Collection<WorldPoint> plants, java.util.Map<WorldPoint, Integer> reachable) {
        WorldPoint best = null;
        double most = 0;
        for (java.util.Map.Entry<WorldPoint, Integer> tile : reachable.entrySet()) {
            long near = plants.stream().filter(p -> p.distanceTo(tile.getKey()) == 1).count();
            double worth = Math.min(near, BOUNTY) - tile.getValue() / 20.0;
            if (near > 0 && (best == null || worth > most)) {
                best = tile.getKey();
                most = worth;
            }
        }
        return best;
    }
}
