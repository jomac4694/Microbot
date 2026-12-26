package net.runelite.client.plugins.microbot.supplies;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What to take on a quest beyond what it requires, and which items will do for which. Quest Helper buys the rest. */
public final class QuestSupplies {
    /** Best first. */
    public static final List<String> FOOD = List.of("shark", "monkfish", "swordfish", "lobster", "tuna", "salmon", "trout",
            "cooked chicken", "cooked meat", "bread", "shrimps");
    /** The walker breaks one on the way to the exchange by itself. Not worth a trip alone. */
    static final String WAY_BACK = "Varrock teleport";
    private static final Map<String, Integer> ALWAYS = items("Stamina potion(4)", 2, WAY_BACK, 2);
    /** Bought this many at once, if that is at most a tenth of the gold there is. */
    static final Map<String, Integer> STOCK = items(WAY_BACK, 6, "Lobster", 1000, "Raw sardine", 50);
    private static final int CASTS = 200; // enough for all fights of one quest
    private static final int DOSE = 17; // prayer points, at the level that protects from melee
    private static final int PROTECTS = 43;

    private static final Pattern KITTEN = Pattern.compile("kitten$");
    private static final Pattern CAT = Pattern.compile("(kitten|cat)$");
    private static final Pattern CATSPEAK = Pattern.compile("^catspeak amulet");
    private static final Pattern COUNTED = Pattern.compile("(\\d+) x (.+)");

    /** For a recommendation, by the words in it. When it offers a choice, the first one named wins. */
    private static final Map<String, Object[]> WORDS = new LinkedHashMap<>();
    private static final Map<String, Map<String, Integer>> EXTRA = new LinkedHashMap<>();

    static {
        word("glory", "Amulet of glory(6)", 1);
        word("games necklace", "Games necklace(8)", 1);
        word("skills necklace", "Skills necklace(6)", 1);
        word("combat bracelet", "Combat bracelet(6)", 1);
        word("varrock", WAY_BACK, 5);
        word("falador", "Falador teleport", 5);
        word("ardougne", "Ardougne teleport", 5);
        word("camelot", "Camelot teleport", 5);
        word("lumberyard", "Lumberyard teleport", 2);
        word("draynor manor", "Draynor manor teleport (tablet)", 2);
        word("stamina", "Stamina potion(4)", 2);
        word("food", "Lobster", 14);

        extra("the knight's sword", "Prayer potion(4)", 2, "Lobster", 14);
        extra("vampyre slayer", "Prayer potion(4)", 1, "Lobster", 14);
        extra("witch's house", "Prayer potion(4)", 2, "Lobster", 14, "Falador teleport", 2);
        extra("fight arena", "Prayer potion(4)", 4, "Lobster", 14);
        extra("tree gnome village", "Prayer potion(4)", 4, "Lobster", 14);
        extra("waterfall quest", "Prayer potion(4)", 2, "Lobster", 14);
        // Few of each: the slave clothes and quest items need the room
        extra("the tourist trap", "Prayer potion(4)", 1, "Lobster", 4, "Waterskin(4)", 3, "Coins", 200);
        extra("sheep herder", "Coins", 200);
        extra("the grand tree", "Prayer potion(4)", 4, "Lobster", 14);
        extra("priest in peril", "Prayer potion(4)", 2, "Lobster", 14);
        extra("demon slayer", "Lobster", 10);
        // Ghasts rot what is not eaten, and the quest needs six free slots. Blooming costs prayer
        extra("nature spirit", "Prayer potion(4)", 2, "Lobster", 13);
        extra("black knights' fortress", "Prayer potion(4)", 2, "Lobster", 14);
        // No bank from the start until the end, so what the quest requires is here as well
        extra("icthlarin's little helper", "Tinderbox", 1, "Waterskin(4)", 3, "Willow logs", 1, "Bucket of sap", 1,
                "Bag of salt", 1, "Coins", 700, "Superantipoison(4)", 1, "Prayer potion(4)", 3, "Lobster", 9,
                "Nardah teleport", 1);
        extra("tribal totem", "Coins", 300);
        extra("a tail of two cats", "Games necklace(8)", 1, WAY_BACK, 4);
        extra("death plateau", "Asgarnian ale", 1, "Coins", 1000);
    }

    /** Not for sale, so only looked for in the bank. For a quest that needs a cat any will do. */
    private static final Map<String, List<Pattern>> BRING = Map.of(
            "icthlarin's little helper", List.of(CAT), "a tail of two cats", List.of(CAT, CATSPEAK),
            "rune mysteries", List.of(KITTEN), "romeo & juliet", List.of(KITTEN), "tribal totem", List.of(KITTEN));
    /** Sardines, only for when a kitten walks along to grow up: see Cat Care. A grown cat needs none. */
    private static final Map<String, Integer> SARDINES = Map.of("rune mysteries", 3, "romeo & juliet", 3, "tribal totem", 4,
            "a tail of two cats", 6);
    /** These need nearly the whole bag, and have no fights: leftover food goes to the bank. */
    private static final Set<String> NO_FOOD = Set.of("death plateau");
    /** Too many to carry with the rest. Quest Helper takes them from the bank, in parts, when it needs them. */
    private static final Map<String, Map<String, Integer>> STASH = Map.of(
            "priest in peril", items("Pure essence", 50), "demon slayer", items("Bones", 25));

    /** Fought with magic, until melee is trained. */
    public static final Set<String> MAGIC = Set.of("vampyre slayer", "witch's house", "fight arena", "tree gnome village",
            "the tourist trap", "the grand tree");
    /** Fought with a blade, because the monster is immune to magic. */
    public static final Set<String> MELEE = Set.of("priest in peril", "nature spirit", "icthlarin's little helper");

    /** The strikes, best first, each with the staff that gives its main rune. */
    public enum Strike {
        FIRE(13, "Staff of fire", "Fire Strike", 2, 4), EARTH(9, "Staff of earth", "Earth Strike", 1, 3),
        WATER(5, "Staff of water", "Water Strike", 1, 2), AIR(1, "Staff of air", "Wind Strike", 0, 1);

        public final int level;
        public final String staff;
        public final String spell;
        final int airRunes;
        /** Its place in the list of spells, and what the autocast varbit says. */
        public final int number;

        Strike(int level, String staff, String spell, int airRunes, int number) {
            this.level = level;
            this.staff = staff;
            this.spell = spell;
            this.airRunes = airRunes;
            this.number = number;
        }

        static Strike best(int magic) {
            for (Strike s : values()) {
                if (s.level <= magic) {
                    return s;
                }
            }
            return AIR;
        }
    }

    private QuestSupplies() {
    }

    static Map<String, Integer> items(Object... namesAndNumbers) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (int i = 0; i < namesAndNumbers.length; i += 2) {
            out.put((String) namesAndNumbers[i], (Integer) namesAndNumbers[i + 1]);
        }
        return Collections.unmodifiableMap(out);
    }

    private static void word(String word, String item, int count) {
        WORDS.put(word, new Object[]{item, count});
    }

    private static void extra(String quest, Object... items) {
        EXTRA.put(quest, items(items));
    }

    static String low(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    static String blade(int attack) {
        return attack >= 40 ? "Rune scimitar" : attack >= 30 ? "Adamant scimitar" : attack >= 20 ? "Mithril scimitar"
                : attack >= 5 ? "Steel scimitar" : "Iron scimitar";
    }

    /** 'Amulet of glory(6)' is 'amulet of glory': any number of charges will do. */
    static String base(String name) {
        return low(name).replaceAll("\\(\\d+\\)$| \\(tablet\\)$", "");
    }

    static boolean isFood(String item) {
        return FOOD.contains(low(item));
    }

    /** What will do for it. Instead of food any better food, but the cheapest that will do first. */
    static List<String> kinds(String item) {
        int i = FOOD.indexOf(low(item));
        if (i < 0) {
            return List.of(base(item));
        }
        List<String> out = new ArrayList<>(FOOD.subList(0, i + 1));
        Collections.reverse(out);
        return out;
    }

    /** One will do of what teleports or saves energy, and most of the food. Of the rest it takes them all. */
    static boolean enough(String item, int wanted, int found) {
        String low = low(item);
        if (isFood(item)) {
            return found >= Math.ceil(wanted * 0.7);
        }
        boolean some = low.contains("teleport") || !base(item).equals(low) && !low.startsWith("prayer potion");
        return found >= (some ? 1 : wanted);
    }

    /** What a fight uses up. */
    static boolean isSupply(String item) {
        String low = low(item);
        return isFood(item) || low.endsWith(" rune") || low.startsWith("prayer potion");
    }

    static boolean isKitten(String low) {
        return KITTEN.matcher(low).find();
    }

    static List<Pattern> bring(String quest) {
        return BRING.getOrDefault(low(quest), List.of());
    }

    static Map<String, Integer> forKitten(String quest) {
        Integer fish = SARDINES.get(low(quest));
        return fish == null ? Map.of() : items("Raw sardine", fish, "Ball of wool", 1);
    }

    static Map<String, Integer> stash(String quest) {
        return STASH.getOrDefault(low(quest), Map.of());
    }

    static boolean needsNoFood(String quest) {
        return NO_FOOD.contains(low(quest));
    }

    /** Turns recommendations into items, and lists in {@code unclear} those it can't. */
    static Map<String, Integer> wanted(List<String> recommended, Supplies.Game game, List<String> unclear) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (String text : recommended) {
            Matcher m = COUNTED.matcher(text);
            int count = m.matches() ? Integer.parseInt(m.group(1)) : 1;
            String name = m.matches() ? m.group(2) : text;
            String sold = game.soldAs(name);
            if (sold != null) {
                out.put(sold, count);
                continue;
            }
            String low = low(name);
            Object[] first = WORDS.entrySet().stream().filter(w -> low.contains(w.getKey()))
                    .min((a, b) -> low.indexOf(a.getKey()) - low.indexOf(b.getKey())).map(Map.Entry::getValue).orElse(null);
            if (first == null) {
                unclear.add(name);
            } else {
                out.put((String) first[0], (Integer) first[1]);
            }
        }
        return out;
    }

    /** Everything to take on this quest. */
    static Map<String, Integer> forQuest(String quest, List<String> recommended, boolean started, Supplies.Game game,
                                         List<String> unclear) {
        String low = low(quest);
        Map<String, Integer> out = wanted(recommended, game, unclear);
        out.putAll(ALWAYS);
        out.putAll(EXTRA.getOrDefault(low, Map.of()));
        // One more to drink on the way in, so that the rest is for the fights
        if (!started && out.containsKey("Prayer potion(4)") && game.prayer() >= PROTECTS
                && game.prayerPoints() <= game.prayer() - DOSE) {
            out.merge("Prayer potion(4)", 1, Integer::sum);
        }
        if (MAGIC.contains(low)) {
            out.putAll(magic(game.magic()));
        }
        if (MELEE.contains(low)) {
            out.put(blade(game.attack()), 1);
        }
        return out;
    }

    static Map<String, Integer> magic(int level) {
        Strike s = Strike.best(level);
        Map<String, Integer> out = new LinkedHashMap<>(items(s.staff, 1, "Mind rune", CASTS));
        if (s.airRunes > 0) {
            out.put("Air rune", CASTS * s.airRunes);
        }
        return out;
    }
}
