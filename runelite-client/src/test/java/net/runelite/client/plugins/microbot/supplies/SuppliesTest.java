package net.runelite.client.plugins.microbot.supplies;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.Test;

import static net.runelite.client.plugins.microbot.supplies.QuestSupplies.items;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class SuppliesTest {
    private static final Map<String, Integer> PRICES = new LinkedHashMap<>();

    static {
        PRICES.putAll(items("Garlic", 50, "Amulet of glory(6)", 12_000, "Lobster", 150, "Falador teleport", 400,
                "Varrock teleport", 600, "Stamina potion(4)", 5_000, "Prayer potion(4)", 9_000, "Air rune", 5, "Mind rune", 5,
                "Staff of fire", 900, "Staff of earth", 900, "Staff of water", 900, "Staff of air", 900, "Pure essence", 3,
                "Iron scimitar", 100, "Steel scimitar", 200, "Bucket of water", 40, "Raw sardine", 30, "Ball of wool", 50));
    }

    /** A pretend game that keeps count of everything, and refuses what the real one would. */
    private static class Pretend implements Supplies.Game {
        final Map<String, Integer> bag = new LinkedHashMap<>();
        final Map<String, Integer> bank = new LinkedHashMap<>();
        final Map<String, Integer> offers = new LinkedHashMap<>();
        final Set<String> worn = new HashSet<>();
        final List<String> trips = new ArrayList<>();
        final List<String> said = new ArrayList<>();
        final List<String> deposited = new ArrayList<>();
        int magic = 13, attack = 1, points = 43;
        boolean far = true, open, follows;

        Pretend bag(Object... i) {
            bag.putAll(items(i));
            return this;
        }

        Pretend bank(Object... i) {
            bank.putAll(items(i));
            return this;
        }

        private static List<Supplies.Stack> stacks(Map<String, Integer> m) {
            return m.entrySet().stream().map(e -> new Supplies.Stack(e.getKey(), e.getValue())).collect(Collectors.toList());
        }

        @Override public List<Supplies.Stack> bag() { return stacks(bag); }
        @Override public List<Supplies.Stack> bank() { assertTrue("reads a closed bank", open); return stacks(bank); }
        @Override public Set<String> worn() { return worn; }
        @Override public int attack() { return attack; }
        @Override public boolean kittenFollows() { return follows; }
        @Override public int magic() { return magic; }
        @Override public int prayer() { return 43; }
        @Override public int prayerPoints() { return points; }

        @Override public boolean openNearestBank(boolean exchangeWillDo) {
            if (far) {
                trips.add("near");
            }
            open = far || exchangeWillDo;
            return open;
        }

        @Override public void openExchangeBank() {
            if (!open) {
                if (!trips.contains("exchange")) {
                    trips.add("exchange");
                }
                far = false;
                open = true;
            }
        }

        @Override public void closeBank() { open = false; }

        @Override public void deposit(String name) {
            assertTrue(open);
            deposited.add(name);
            bank.merge(name, bag.remove(name), Integer::sum);
        }

        @Override public void depositAll() { new ArrayList<>(bag.keySet()).forEach(this::deposit); }

        @Override public void withdraw(String name, int count) {
            assertTrue(open);
            int left = bank.getOrDefault(name, 0) - count;
            assertTrue("takes more " + name + " than there is", count > 0 && left >= 0);
            if (left == 0) {
                bank.remove(name);
            } else {
                bank.put(name, left);
            }
            bag.merge(name, count, Integer::sum);
        }

        @Override public String soldAs(String name) {
            return PRICES.keySet().stream().filter(name::equalsIgnoreCase).findFirst().orElse(null);
        }

        @Override public int price(String item) { return PRICES.getOrDefault(item, 0); }

        @Override public void buy(List<Supplies.Offer> all) {
            assertFalse(open);
            for (Supplies.Offer o : all) {
                offers.put(o.item, o.count);
                int cost = o.count * o.each;
                assertTrue("not enough gold for " + o.item, bag.getOrDefault("Coins", 0) >= cost);
                bag.merge("Coins", -cost, Integer::sum);
                bank.merge(o.item, o.count, Integer::sum);
            }
        }

        @Override public void say(String what) { said.add(what); }

        Pretend prepare(String quest, String... recommended) {
            new Supplies(this, 100_000).prepare(quest, List.of(recommended), false);
            assertFalse("leaves the bank open", open);
            return this;
        }
    }

    private static Pretend game() {
        return new Pretend();
    }

    private static int sum(Collection<Integer> all) {
        return all.stream().mapToInt(i -> i).sum();
    }

    @Test
    public void understandsRecommendations() {
        List<String> unclear = new ArrayList<>();
        assertEquals(items("Garlic", 1, "Lobster", 14, "Falador teleport", 5, "Bucket of water", 4),
                QuestSupplies.wanted(List.of("Garlic", "Food", "Teleport to Falador, Amulet of Glory, or Combat Bracelet",
                        "Combat equipment", "4 x Bucket of water"), game(), unclear));
        assertEquals(List.of("Combat equipment"), unclear);
    }

    @Test
    public void knowsWhenItHasEnough() {
        assertFalse(QuestSupplies.enough("Bucket of water", 4, 1));
        assertTrue(QuestSupplies.enough("Trout", 8, 6));
        assertFalse(QuestSupplies.enough("Trout", 8, 5));
        assertTrue(QuestSupplies.enough("Falador teleport", 5, 1));
        assertFalse(QuestSupplies.enough("Prayer potion(4)", 2, 1));
    }

    @Test
    public void goesNowhereWithEverythingInTheBag() {
        Pretend g = game().bag("Falador teleport", 40, "Stamina potion(2)", 1).prepare("X", "Teleports to Falador");
        assertEquals(List.of(), g.trips);
    }

    @Test
    public void theNearestBankSavesTheTrip() {
        Pretend g = game().bag("Burnt meat", 1).bank("Garlic", 1, "Stamina potion(4)", 9, "Varrock teleport", 4)
                .prepare("X", "Garlic");
        assertEquals(List.of("near"), g.trips);
        assertEquals(items("Garlic", 1, "Stamina potion(4)", 2, "Varrock teleport", 2), g.bag);
    }

    @Test
    public void takesATeleportAlongWhenItHasToBuy() {
        Pretend g = game().bank("Coins", 90_000, "Stamina potion(4)", 9, "Varrock teleport", 4).prepare("X", "Garlic");
        assertEquals(List.of("near", "exchange"), g.trips);
        assertEquals(items("Garlic", 1), g.offers);
        assertEquals(1, (int) g.bag.get("Garlic"));
        assertEquals(2, (int) g.bag.get("Varrock teleport"));
    }

    @Test
    public void buysWhatIsMissingAndBanksLeftovers() {
        Pretend g = game().bag("Coins", 50, "Burnt meat", 1)
                .bank("Coins", 9_000_000, "Amulet of glory(2)", 1, "Stamina potion(4)", 97, "Varrock teleport", 9);
        g.prepare("X", "Garlic", "Amulet of Glory");
        assertEquals("a part-used amulet will do", items("Garlic", 1), g.offers);
        assertTrue(g.bank.containsKey("Burnt meat"));
        assertEquals(2, (int) g.bag.get("Stamina potion(4)"));
    }

    @Test
    public void doesNotBuyWhatIsWorn() {
        Pretend g = game().bag("Stamina potion(4)", 1);
        g.worn.add("Garlic");
        g.prepare("X", "Garlic");
        assertEquals(List.of(), g.trips);
    }

    @Test
    public void keepsToTheLimit() {
        Pretend g = game().bag("Coins", 50_000);
        new Supplies(g, 1_000).prepare("X", List.of("Garlic", "Amulet of Glory"), false);
        assertEquals(items("Garlic", 1), g.offers);
        assertTrue(g.said.stream().anyMatch(s -> s.contains("over the limit")));
    }

    @Test
    public void onlyFillsUpWhatTheBagIsShortOf() {
        Pretend g = game().bag("Lobster", 7, "Raw sardine", 3, "Ball of wool", 1).bank("Lobster", 993, "Raw sardine", 78);
        new Supplies(g, null).get(items("Lobster", 8, "Raw sardine", 5, "Ball of wool", 1), true);
        assertEquals(items("Lobster", 8, "Raw sardine", 5, "Ball of wool", 1), g.bag);
        assertEquals("nothing to buy, so no exchange and no teleport for it", List.of("near"), g.trips);
    }

    @Test
    public void aTripForTrainingKeepsTheKitten() {
        Pretend g = game().bag("Pet kitten", 1, "Bones", 3).bank("Lobster", 9);
        new Supplies(g, null).get(items("Lobster", 8), true);
        assertEquals(items("Pet kitten", 1, "Lobster", 8), g.bag);
    }

    @Test
    public void saysSoWhenItCanNotGetSomething() {
        Pretend g = game().bank("Coins", 100);
        try {
            new Supplies(g, 1_000_000).get(items("Unheard of", 8), true);
            fail();
        } catch (Supplies.Failed e) {
            assertTrue(e.getMessage(), e.getMessage().contains("8 Unheard of"));
        }
    }

    @Test
    public void aRefillNeverBuys() {
        Pretend g = game().bank("Raw sardine", 9);
        assertTrue(new Supplies(g, null).refill(items("Raw sardine", 5)));
        assertEquals(items("Raw sardine", 5), g.bag);
        g = game().bank("Coins", 9_000_000);
        assertFalse(new Supplies(g, null).refill(items("Raw sardine", 5)));
        assertEquals(List.of("near"), g.trips);
        g.far = false;
        g.bank("Raw sardine", 9);
        assertTrue("beside it, its bank will do", new Supplies(g, null).refill(items("Raw sardine", 5)));
        assertEquals(items(), g.offers);
    }

    @Test
    public void buysInBulkOnlyWithPlentyOfGold() {
        for (int[] c : new int[][]{{7_000_000, 1000}, {90_000, 8}}) {
            Pretend g = game().bank("Coins", c[0]);
            new Supplies(g, null).get(items("Lobster", 8), true);
            assertEquals(items("Lobster", c[1]), g.offers);
            assertEquals(8, (int) g.bag.get("Lobster"));
        }
    }

    @Test
    public void leavesAStoreInTheBank() {
        for (int[] c : new int[][]{{45, 1}, {20, 2}}) {
            Pretend g = game().bag("Pure essence", 5).bank("Pure essence", c[0], "Coins", 9_000, "Varrock teleport", 3);
            new Supplies(g, null).get(items("Pure essence", 50), false);
            assertEquals(c[1], g.trips.size());
            assertEquals(50, (int) g.bank.get("Pure essence"));
            assertFalse(g.bag.containsKey("Pure essence"));
        }
    }

    @Test
    public void halfwayItOnlyGoesBackForWhatRanOut() {
        Pretend g = game().bag("Diary", 1, "Air rune", 150, "Mind rune", 150, "Prayer potion(2)", 1, "Cheese", 2, "Trout", 3)
                .bank("Coins", 9_000_000, "Lobster", 14);
        g.worn.add("Staff of fire");
        new Supplies(g, null).prepare("Witch's House", List.of("Garlic"), true);
        assertEquals(List.of(), g.trips);
        g.bag.remove("Trout");
        new Supplies(g, null).prepare("Witch's House", List.of("Garlic"), true);
        assertEquals(14, (int) g.bag.get("Lobster"));
        assertEquals("a quest item must never be banked", List.of(), g.deposited);
    }

    @Test
    public void bringsACatAndKeepsTheOneItHas() {
        Pretend g = game().bank("Pet kitten", 1, "Overgrown cat", 1, "Coins", 9_000_000).prepare("Icthlarin's Little Helper");
        assertEquals(1, g.bag.keySet().stream().filter(n -> n.matches(".*(cat|kitten)")).count());
        g = game().bag("Pet cat", 1, "Bones", 3).bank("Coins", 9_000_000).prepare("Icthlarin's Little Helper");
        assertTrue(g.bag.containsKey("Pet cat"));
        assertFalse(g.bag.containsKey("Bones"));
    }

    @Test
    public void onlyAKittenComesAlongToGrow() {
        Pretend g = game().bank("Pet cat", 1, "Coins", 90_000, "Raw sardine", 9).prepare("Tribal Totem");
        assertFalse(g.bag.containsKey("Pet cat"));
        assertFalse("a grown cat needs no fish", g.bag.containsKey("Raw sardine"));
        g = game().bank("Pet kitten", 1, "Coins", 90_000, "Raw sardine", 9, "Ball of wool", 2).prepare("Tribal Totem");
        assertEquals(4, (int) g.bag.get("Raw sardine"));
        assertTrue(g.bag.containsKey("Pet kitten") && g.bag.containsKey("Ball of wool"));
        g = game().bag("Coins", 90_000, "Stamina potion(4)", 2).bank("Raw sardine", 9);
        g.follows = true;
        assertEquals("one that walks along already", 4, (int) g.prepare("Tribal Totem").bag.get("Raw sardine"));
    }

    @Test
    public void makesRoomForAQuestThatNeedsTheWholeBag() {
        assertNull(game().bag("Lobster", 9, "Coins", 5_000).prepare("Death Plateau").bag.get("Lobster"));
    }

    @Test
    public void betterFoodWillDoAndTheCheapFoodGoesFirst() {
        Pretend g = game().bag("Lobster", 10, "Prayer potion(4)", 2, "Stamina potion(4)", 1).prepare("Waterfall Quest");
        assertEquals(List.of(), g.trips);
        g = game().bank("Shark", 20, "Lobster", 3, "Trout", 9, "Prayer potion(4)", 9, "Stamina potion(4)", 9)
                .prepare("Waterfall Quest");
        assertEquals(3, (int) g.bag.get("Lobster"));
        assertEquals(11, (int) g.bag.get("Shark"));
        assertEquals(items(), g.offers);
    }

    @Test
    public void onePartUsedPotionIsNotEnoughForALongFight() {
        Pretend g = game().bag("Prayer potion(2)", 1, "Lobster", 5, "Stamina potion(3)", 1, "Air rune", 400, "Mind rune", 331)
                .bank("Prayer potion(1)", 1, "Prayer potion(4)", 7, "Lobster", 20, "Varrock teleport", 4);
        g.worn.add("Staff of fire");
        g.prepare("Fight Arena");
        assertEquals("the fullest first", 3, (int) g.bag.get("Prayer potion(4)"));
        assertEquals(14, (int) g.bag.get("Lobster"));
        assertEquals(List.of("near"), g.trips);
    }

    @Test
    public void bringsAnExtraPotionWhenPrayerIsLow() {
        for (int[] c : new int[][]{{43, 2}, {30, 2}, {5, 3}}) {
            Pretend g = game().bank("Lobster", 14, "Prayer potion(4)", 9, "Stamina potion(4)", 9);
            g.points = c[0];
            assertEquals(c[1], (int) g.prepare("Waterfall Quest").bag.get("Prayer potion(4)"));
        }
    }

    @Test
    public void bringsStaffAndRunesForTheMagicLevel() {
        Object[][] all = {{1, "Staff of air", null}, {5, "Staff of water", 200}, {12, "Staff of earth", 200},
                {13, "Staff of fire", 400}, {60, "Staff of fire", 400}};
        for (Object[] c : all) {
            Map<String, Integer> m = QuestSupplies.magic((int) c[0]);
            assertEquals(1, (int) m.get(c[1]));
            assertEquals(200, (int) m.get("Mind rune"));
            assertEquals(c[2], m.get("Air rune"));
        }
    }

    @Test
    public void aQuestMagicCanNotWinGetsABlade() {
        Pretend g = game().bag("Cattleprod", 1).bank("Coins", 200_000, "Lobster", 14, "Stamina potion(4)", 2,
                "Varrock teleport", 6, "Prayer potion(4)", 2).prepare("Priest in Peril");
        assertEquals(items("Pure essence", 50, "Iron scimitar", 1), g.offers);
        assertTrue(g.bag.containsKey("Iron scimitar"));
        assertFalse(g.bag.containsKey("Pure essence") || g.bag.containsKey("Cattleprod"));
        assertTrue(sum(g.bag.values()) > 0);
    }

    @Test
    public void neverOffersMoreGoldThanThereIs() {
        Pretend g = game().bag("Coins", 1_000).bank("Coins", 500).prepare("X", "Garlic", "Amulet of Glory");
        assertEquals("the potions and the amulet cost too much", items("Garlic", 1), g.offers);
    }
}
