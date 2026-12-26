package net.runelite.client.plugins.microbot.supplies;

import java.util.List;
import java.util.Optional;
import net.runelite.api.NPC;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.util.dialogues.Rs2Dialogue;

import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

/** Gets a kitten to raise, and puts the grown cat away. Cat Care looks after it in between. */
final class Kitten {
    private static final WorldPoint GERTRUDE = new WorldPoint(3150, 3412, 0);
    private static final List<String> BUYING = List.of("Do you have any more kittens?", "Yes please.");
    private static final String GROWN = "^(pet|lazy|wily|hell) ?cat$"; // an overgrown one is of no use

    private static final int PRICE = 100;

    private final GameSupplies game;

    Kitten(GameSupplies game) {
        this.game = game;
    }

    private static boolean isGrown(Supplies.Stack s) {
        return QuestSupplies.low(s.name).matches(GROWN);
    }

    private static boolean isKitten(Supplies.Stack s) {
        return QuestSupplies.isKitten(QuestSupplies.low(s.name));
    }

    private static int count(List<Supplies.Stack> stacks) {
        return stacks.stream().filter(s -> s.name.equals("Coins")).mapToInt(s -> s.count).sum();
    }

    private boolean isHere() {
        return game.bag().stream().anyMatch(Kitten::isKitten)
                || Microbot.getClientThread().runOnClientThreadOptional(() -> {
                    NPC follower = Microbot.getClient().getFollower();
                    return follower != null && follower.getName() != null
                            && QuestSupplies.isKitten(QuestSupplies.low(follower.getName()));
                }).orElse(false);
    }

    private void openBank() {
        if (!game.openNearestBank(true)) {
            game.openExchangeBank();
        }
    }

    /** One that is with us or in the bank. Only buys one if asked to. */
    boolean fetch(boolean buy) {
        if (isHere()) {
            return true;
        }
        openBank();
        Optional<Supplies.Stack> kitten = game.bank().stream().filter(Kitten::isKitten).findFirst();
        kitten.ifPresent(k -> game.withdraw(k.name, 1));
        if (kitten.isEmpty() && buy && count(game.bag()) < PRICE) {
            if (count(game.bank()) < PRICE) {
                throw new Supplies.Failed("no gold for a kitten");
            }
            game.withdraw("Coins", PRICE);
        }
        game.closeBank();
        if (kitten.isPresent() || !buy) {
            return kitten.isPresent();
        }
        game.say("no kitten left: buying one from Gertrude for 100 gold");
        game.walk(GERTRUDE);
        for (int tries = 0; tries < 3 && !isHere(); tries++) {
            game.ready();
            Microbot.getRs2NpcCache().query().withName("Gertrude").interact("Talk-to");
            sleepUntil(Rs2Dialogue::isInDialogue, 5_000);
            for (int i = 0; i < 40 && !isHere() && Rs2Dialogue.isInDialogue(); i++) {
                game.ready();
                Optional<String> choice = BUYING.stream().filter(o -> Rs2Dialogue.hasDialogueOption(o, true)).findFirst();
                if (choice.isPresent()) {
                    Rs2Dialogue.clickOption(choice.get(), true);
                } else if (Rs2Dialogue.hasContinue()) {
                    Rs2Dialogue.clickContinue();
                }
                sleepUntil(() -> isHere(), 700);
            }
        }
        if (!isHere()) {
            throw new Supplies.Failed("could not get a kitten from Gertrude");
        }
        return true;
    }

    /** Puts a grown cat in the bank, out of harm's way: it is lost when the character dies. True when there is one there. */
    boolean bankCat() {
        openBank();
        game.bag().stream().filter(Kitten::isGrown).forEach(c -> game.deposit(c.name));
        boolean there = game.bank().stream().anyMatch(Kitten::isGrown);
        game.closeBank();
        return there;
    }
}
