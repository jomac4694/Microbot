package net.runelite.client.plugins.microbot.supplies;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static net.runelite.client.plugins.microbot.supplies.QuestSupplies.WAY_BACK;
import static net.runelite.client.plugins.microbot.supplies.QuestSupplies.base;
import static net.runelite.client.plugins.microbot.supplies.QuestSupplies.enough;
import static net.runelite.client.plugins.microbot.supplies.QuestSupplies.isFood;
import static net.runelite.client.plugins.microbot.supplies.QuestSupplies.kinds;
import static net.runelite.client.plugins.microbot.supplies.QuestSupplies.low;

/**
 * Gets items from the nearest bank, and only what no bank has from the Grand Exchange. Decides; the clicking is behind
 * {@link Game}, so that it can be tested without one.
 */
public final class Supplies {
    private static final int SLOTS = 8;
    private static final int LIMIT = 100_000;

    /** A number of one item, under its full name. */
    static final class Stack {
        final String name;
        final int count;

        Stack(String name, int count) {
            this.name = name;
            this.count = count;
        }
    }

    static final class Offer {
        final String item;
        final int count;
        final int each;

        Offer(String item, int count, int each) {
            this.item = item;
            this.count = count;
            this.each = each;
        }
    }

    /** What went wrong, in words for the user. */
    static final class Failed extends RuntimeException {
        Failed(String why) {
            super(why);
        }
    }

    interface Game {
        /** Without bank notes, which look like the item but can't be used. */
        List<Stack> bag();

        /** Only with the bank open. */
        List<Stack> bank();

        Set<String> worn();

        int attack();

        boolean kittenFollows();

        int magic();

        int prayer();

        int prayerPoints();

        /** False when there is none, or it is the one at the exchange and that won't do. Then it has not moved. */
        boolean openNearestBank(boolean exchangeWillDo);

        void openExchangeBank();

        void closeBank();

        void deposit(String name);

        void depositAll();

        void withdraw(String name, int count);

        /** Its exact name, or null when it is not for sale. */
        String soldAs(String name);

        int price(String item);

        /** Places the offers at the exchange, waits for them and collects to the bank. */
        void buy(List<Offer> offers);

        void say(String what);
    }

    private final Game game;
    private final Integer limit;

    /** Without a limit the gold there is decides. */
    Supplies(Game game, Integer limit) {
        this.game = game;
        this.limit = limit;
    }

    private static Map<String, Integer> count(List<Stack> stacks) {
        return stacks.stream().collect(Collectors.toMap(s -> base(s.name), s -> s.count, Integer::sum, LinkedHashMap::new));
    }

    @SafeVarargs
    private static int found(String item, Map<String, Integer>... places) {
        int n = 0;
        for (Map<String, Integer> p : places) {
            for (String kind : kinds(item)) {
                n += p.getOrDefault(kind, 0);
            }
        }
        return n;
    }

    private static boolean hasFood(Map<String, Integer> bag) {
        return QuestSupplies.FOOD.stream().anyMatch(bag::containsKey);
    }

    /** Is there nothing left to buy or to fetch? */
    @SafeVarargs
    private static boolean done(Map<String, Integer> items, boolean started, Map<String, Integer>... places) {
        // Halfway through a quest whatever food is left will do: no trip just for better food
        boolean fed = started && hasFood(places[0]);
        return items.entrySet().stream().allMatch(i -> i.getKey().equals(WAY_BACK) || fed && isFood(i.getKey())
                || enough(i.getKey(), started ? 1 : i.getValue(), found(i.getKey(), places)));
    }

    /** Before a quest. When it was already under way it only goes back for supplies that have run out. */
    void prepare(String quest, List<String> recommended, boolean started) {
        List<String> unclear = new ArrayList<>();
        Map<String, Integer> items = QuestSupplies.forQuest(quest, recommended, started, game, unclear);
        if (started) {
            items.keySet().removeIf(i -> !QuestSupplies.isSupply(i));
        } else {
            if (!QuestSupplies.stash(quest).isEmpty()) {
                get(QuestSupplies.stash(quest), false);
            }
            unclear.forEach(u -> game.say("recommended, but not something I can buy: " + u));
        }
        Set<String> worn = game.worn().stream().map(QuestSupplies::base).collect(Collectors.toSet());
        items.keySet().removeIf(i -> worn.contains(base(i)));
        Map<String, Integer> bag = count(game.bag());
        boolean look = !started && (!toBring(quest).isEmpty() || QuestSupplies.needsNoFood(quest) && hasFood(bag)
                || !done(forKitten(quest), false, bag));
        if (done(items, started, bag) && !look) {
            return;
        }
        game.say("getting " + String.join(", ", items.keySet()));
        if (atNearestBank(items, quest, started)) {
            return;
        }
        game.openExchangeBank();
        bankLeftovers(items, quest, started);
        buyMissing(items, count(game.bag()), false);
        game.openExchangeBank();
        take(items);
        bring(quest, started);
        game.closeBank();
    }

    /** Makes sure of these. Takes them along, or leaves everything in the bank. */
    void get(Map<String, Integer> items, boolean carry) {
        if (carry ? atNearestBank(items, "", false) : leftInNearestBank(items)) {
            return;
        }
        game.openExchangeBank();
        game.depositAll();
        buyMissing(items, Map.of(), true);
        game.openExchangeBank();
        Map<String, Integer> bank = count(game.bank());
        String missing = items.entrySet().stream().filter(i -> bank.getOrDefault(base(i.getKey()), 0) < i.getValue())
                .map(i -> i.getValue() + " " + i.getKey()).collect(Collectors.joining(", "));
        if (carry && missing.isEmpty()) {
            take(items);
        }
        game.closeBank();
        if (!missing.isEmpty()) {
            throw new Failed("could not get " + missing + "; perhaps not enough gold");
        }
    }

    /**
     * Fills up at the nearest bank, without ever buying. False when it had none.
     */
    boolean refill(Map<String, Integer> items) {
        if (!game.openNearestBank(true)) {
            return false;
        }
        take(items);
        boolean some = items.keySet().stream().allMatch(i -> found(i, count(game.bag())) > 0);
        game.closeBank();
        return some;
    }

    private boolean atNearestBank(Map<String, Integer> items, String quest, boolean started) {
        if (!game.openNearestBank(false)) {
            return false;
        }
        bankLeftovers(items, quest, started);
        Map<String, Integer> all = new LinkedHashMap<>(items);
        all.merge(WAY_BACK, 2, Math::max);
        take(quest.isEmpty() && done(items, started, count(game.bag()), count(game.bank())) ? items : all);
        bring(quest, started);
        // What the bank has but the bag had no room for is no reason to go and buy it
        boolean done = done(items, started, count(game.bag()), count(game.bank()));
        game.closeBank();
        return done;
    }

    private boolean leftInNearestBank(Map<String, Integer> items) {
        if (!game.openNearestBank(false)) {
            return false;
        }
        game.depositAll();
        boolean done = items.entrySet().stream().allMatch(i -> enough(i.getKey(), i.getValue(), found(i.getKey(), count(game.bank()))));
        if (!done) {
            take(Map.of(WAY_BACK, 1));
        }
        game.closeBank();
        return done;
    }

    private void bankLeftovers(Map<String, Integer> items, String quest, boolean started) {
        if (started) {
            return; // it may be a quest item
        }
        Set<String> keep = items.keySet().stream().map(QuestSupplies::base).collect(Collectors.toCollection(HashSet::new));
        keep.add("coins");
        if (!QuestSupplies.needsNoFood(quest)) {
            keep.addAll(QuestSupplies.FOOD);
        }
        forKitten(quest).keySet().forEach(i -> keep.add(base(i)));
        Set<String> seen = new HashSet<>();
        for (Stack s : game.bag()) {
            String low = low(s.name);
            if (!keep.contains(base(low)) && !low.contains("teleport") && !(quest.isEmpty() && QuestSupplies.isKitten(low))
                    && QuestSupplies.bring(quest).stream().noneMatch(p -> p.matcher(low).find()) && seen.add(low)) {
                game.deposit(s.name);
            }
        }
    }

    /** Fills up to the wanted number, the fullest potions first. */
    private void take(Map<String, Integer> items) {
        Map<String, Integer> bag = count(game.bag());
        List<Stack> bank = game.bank();
        items.forEach((item, n) -> {
            int missing = n - found(item, bag);
            if (enough(item, n, found(item, bag)) && !isFood(item)) {
                return;
            }
            for (String kind : kinds(item)) {
                List<Stack> stock = bank.stream().filter(s -> base(s.name).equals(kind))
                        .sorted(Comparator.comparing((Stack s) -> s.name).reversed()).collect(Collectors.toList());
                for (Stack s : stock) {
                    int count = Math.min(missing, s.count);
                    if (count > 0) {
                        game.withdraw(s.name, count);
                        missing -= count;
                    }
                }
            }
        });
    }

    private List<Pattern> toBring(String quest) {
        List<Stack> bag = game.bag();
        return QuestSupplies.bring(quest).stream().filter(p -> bag.stream().noneMatch(s -> p.matcher(low(s.name)).find()))
                .collect(Collectors.toList());
    }

    /** What a kitten needs on this quest, and nothing when there is no kitten with us. */
    private Map<String, Integer> forKitten(String quest) {
        boolean here = game.kittenFollows() || game.bag().stream().anyMatch(s -> QuestSupplies.isKitten(low(s.name)));
        return here ? QuestSupplies.forKitten(quest) : Map.of();
    }

    private void bring(String quest, boolean started) {
        if (started) {
            return;
        }
        for (Pattern p : toBring(quest)) {
            game.bank().stream().filter(s -> p.matcher(low(s.name)).find()).findFirst().ifPresent(s -> game.withdraw(s.name, 1));
        }
        take(forKitten(quest));
    }

    /** With offers 20% over the price, so that they go through at once. Exact: no part-used ones, and no more than needed. */
    private void buyMissing(Map<String, Integer> items, Map<String, Integer> bag, boolean exact) {
        Map<String, Integer> bank = count(game.bank());
        int gold = bank.getOrDefault("coins", 0) + count(game.bag()).getOrDefault("coins", 0);
        int most = Math.min(gold, limit != null ? limit : Math.max(LIMIT, gold / 10));
        List<Offer> need = new ArrayList<>();
        items.forEach((item, wanted) -> {
            int n = exact ? wanted - bank.getOrDefault(base(item), 0) : wanted;
            if (exact ? n <= 0 : enough(item, wanted, found(item, bag, bank))) {
                return;
            }
            int each = (int) Math.ceil(game.price(item) * 1.2) + 1;
            int many = QuestSupplies.STOCK.getOrDefault(item, 0);
            boolean bulk = many > n && (long) many * each <= Math.min(gold / 10, most);
            if (each > 1) {
                need.add(new Offer(item, bulk ? many : n, each));
            } else {
                game.say("no price for " + item + ", skipping it");
            }
        });
        need.sort(Comparator.comparingLong(o -> (long) o.each * o.count));
        List<Offer> offers = new ArrayList<>();
        long cost = 0;
        for (Offer o : need) {
            long price = (long) o.each * o.count;
            if (cost + price > most) {
                game.say(String.format("%d %s would go over the limit of %,d gold, skipping it", o.count, o.item, most));
            } else if (offers.size() < SLOTS) {
                game.say(String.format("buying %d %s for up to %,d gold", o.count, o.item, price));
                offers.add(o);
                cost += price;
            }
        }
        if (offers.isEmpty()) {
            game.closeBank();
            return;
        }
        int inBag = count(game.bag()).getOrDefault("coins", 0);
        if (inBag < cost) {
            game.withdraw("Coins", (int) cost - inBag);
        }
        game.closeBank();
        game.buy(offers);
    }
}
