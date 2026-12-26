package net.runelite.client.plugins.microbot.supplies;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.runelite.api.NPC;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.catcare.CatCare;
import net.runelite.client.plugins.microbot.ScriptPauseController;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.plugins.microbot.util.bank.enums.BankLocation;
import net.runelite.client.plugins.microbot.util.equipment.Rs2Equipment;
import net.runelite.client.plugins.microbot.util.grandexchange.Rs2GrandExchange;
import net.runelite.client.plugins.microbot.util.grandexchange.models.WikiPrice;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.inventory.Rs2ItemModel;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;
import net.runelite.client.plugins.microbot.util.walker.WalkerState;

import static net.runelite.client.plugins.microbot.util.Global.sleep;
import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

/** The real game. Every action first waits while the user has the scripts paused, and gives up when told to stop. */
public final class GameSupplies implements Supplies.Game {
    private static final int TRIES = 4;
    private static final int LEGS = 20; // a long way takes more than one walk
    private static final int NO_CLOSER = 3;

    private final BooleanSupplier stopped;
    private final Consumer<String> say;

    public GameSupplies(BooleanSupplier stopped, Consumer<String> say) {
        this.stopped = stopped;
        this.say = say;
    }

    void ready() {
        while (ScriptPauseController.isPaused() && !stopped.getAsBoolean()) {
            sleep(300);
        }
        if (stopped.getAsBoolean() || Thread.currentThread().isInterrupted()) {
            throw new Supplies.Failed("stopped");
        }
        if (!Microbot.isLoggedIn()) {
            throw new Supplies.Failed("not logged in");
        }
    }

    private static List<Supplies.Stack> stacks(Collection<Rs2ItemModel> items) {
        return items.stream().filter(i -> i.getName() != null)
                .map(i -> new Supplies.Stack(i.getName(), i.getQuantity())).collect(Collectors.toList());
    }

    @Override
    public List<Supplies.Stack> bag() {
        return stacks(Rs2Inventory.all(i -> !i.isNoted()));
    }

    @Override
    public List<Supplies.Stack> bank() {
        if (!Rs2Bank.isOpen()) {
            throw new Supplies.Failed("the bank closed by itself");
        }
        return stacks(Rs2Bank.bankItems());
    }

    @Override
    public Set<String> worn() {
        return Rs2Equipment.items().stream().map(Rs2ItemModel::getName).collect(Collectors.toSet());
    }

    @Override
    public int attack() {
        return Rs2Player.getRealSkillLevel(Skill.ATTACK);
    }

    /** Takes a grown cat that follows into the bag. */
    void collectCat() {
        CatCare.collectGrown();
    }

    @Override
    public boolean kittenFollows() {
        return Microbot.getClientThread().runOnClientThreadOptional(() -> {
            NPC follower = Microbot.getClient().getFollower();
            return follower != null && follower.getName() != null
                    && QuestSupplies.isKitten(QuestSupplies.low(follower.getName()));
        }).orElse(false);
    }

    @Override
    public int magic() {
        return Rs2Player.getRealSkillLevel(Skill.MAGIC);
    }

    @Override
    public int prayer() {
        return Rs2Player.getRealSkillLevel(Skill.PRAYER);
    }

    @Override
    public int prayerPoints() {
        return Rs2Player.getBoostedSkillLevel(Skill.PRAYER);
    }

    @Override
    public boolean openNearestBank(boolean exchangeWillDo) {
        ready();
        BankLocation bank = Rs2Bank.getNearestBank();
        if (bank == null || bank == BankLocation.GRAND_EXCHANGE && !exchangeWillDo) {
            return false;
        }
        say("to the nearest bank: " + bank.name());
        walk(bank.getWorldPoint());
        openBank();
        return true;
    }

    @Override
    public void openExchangeBank() {
        if (Rs2Bank.isOpen()) {
            return;
        }
        Rs2GrandExchange.closeExchange();
        walk(BankLocation.GRAND_EXCHANGE.getWorldPoint());
        openBank();
    }

    /** A click can miss, or land on the welcome screen just after logging in. */
    void openBank() {
        for (int i = 0; i < TRIES; i++) {
            ready();
            Rs2Bank.openBank();
            if (sleepUntil(() -> Rs2Bank.isOpen() && !Rs2Bank.bankItems().isEmpty(), 3_000)) {
                return;
            }
        }
        throw new Supplies.Failed("the bank did not open");
    }

    /** Fills up at the nearest bank, without buying anything, and goes back to where it was. */
    public boolean refill(Map<String, Integer> items) {
        WorldPoint from = Rs2Player.getWorldLocation();
        boolean some = new Supplies(this, null).refill(items);
        if (from != null) {
            walk(from);
        }
        return some;
    }

    /** Goes on for as long as it gets anywhere. */
    void walk(WorldPoint to) {
        WorldPoint last = null;
        int stuck = 0;
        for (int i = 0; i < LEGS; i++) {
            ready();
            WorldPoint at = Rs2Player.getWorldLocation();
            if (at != null && at.distanceTo(to) <= 5) {
                return;
            }
            stuck = at != null && at.equals(last) ? stuck + 1 : 0;
            if (stuck >= NO_CLOSER) {
                break;
            }
            last = at;
            if (Rs2Walker.walkWithState(to, 5) == WalkerState.ARRIVED) {
                return;
            }
        }
        ready();
        throw new Supplies.Failed("could not get to " + to.getX() + ", " + to.getY());
    }

    @Override
    public void closeBank() {
        ready();
        Rs2Bank.closeBank();
        sleepUntil(() -> !Rs2Bank.isOpen(), 1_800);
    }

    @Override
    public void deposit(String name) {
        ready();
        Rs2Bank.depositAll(name, true);
        sleepUntil(() -> !Rs2Inventory.hasItem(name, true), 1_800);
    }

    @Override
    public void depositAll() {
        ready();
        Rs2Bank.depositAll();
        sleepUntil(Rs2Inventory::isEmpty, 1_800);
    }

    @Override
    public void withdraw(String name, int count) {
        ready();
        int before = Rs2Inventory.itemQuantity(name, true);
        Rs2Bank.setWithdrawAs(false);
        Rs2Bank.withdrawX(name, count, true);
        sleepUntil(() -> Rs2Inventory.itemQuantity(name, true) >= before + count || Rs2Inventory.isFull(), 1_800);
    }

    private static int id(String name) {
        ItemManager items = Microbot.getItemManager();
        return items.search(name).stream().filter(i -> i.getName().equalsIgnoreCase(name)).map(i -> i.getId())
                .findFirst().orElse(-1);
    }

    @Override
    public String soldAs(String name) {
        return Microbot.getItemManager().search(name).stream().map(i -> i.getName())
                .filter(n -> n.equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    @Override
    public int price(String item) {
        int id = id(item);
        WikiPrice price = id < 0 ? null : Rs2GrandExchange.getRealTimePrices(id);
        return price == null ? 0 : price.buyPrice;
    }

    @Override
    public void buy(List<Supplies.Offer> offers) {
        ready();
        for (Supplies.Offer o : offers) {
            if (!Rs2GrandExchange.isOpen() && !Rs2GrandExchange.openExchange()) {
                throw new Supplies.Failed("the exchange did not open");
            }
            ready();
            if (!Rs2GrandExchange.buyItem(o.item, o.each, o.count)) {
                say("could not place the offer for " + o.item);
            }
        }
        sleepUntil(Rs2GrandExchange::hasFinishedBuyingOffers, 30_000);
        ready();
        Rs2GrandExchange.collectAllToBank();
        sleep(600);
        Rs2GrandExchange.closeExchange();
        sleepUntil(() -> !Rs2GrandExchange.isOpen(), 1_800);
    }

    @Override
    public void say(String what) {
        say.accept(what);
    }
}
