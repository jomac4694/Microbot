package net.runelite.client.plugins.microbot.questhelper;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.questhelper.questhelpers.QuestHelper;
import net.runelite.client.plugins.microbot.questhelper.requirements.item.ItemRequirement;
import net.runelite.client.plugins.microbot.supplies.QuestSupplies;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.inventory.Rs2ItemModel;

import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

/** Makes room in a full bag, by banking what neither the quest nor a fight needs. */
@Slf4j
final class QuestLeftovers {
    private static final Pattern KEEP = Pattern.compile("^coins$|teleport|stamina potion|prayer potion| rune$|^staff|scimitar$"
            + "|essence$|^bones$|kitten$|^raw sardine$|^ball of wool$");

    private QuestLeftovers() {
    }

    /** What isn't for sale may be a quest item, so that stays. */
    static Set<String> of(Collection<Rs2ItemModel> bag, Set<Integer> ids, Set<String> names, Predicate<String> isSold) {
        return bag.stream().filter(i -> i.getName() != null && !ids.contains(i.getId()))
                .map(Rs2ItemModel::getName).filter(n -> isLeftover(n, names, isSold))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    static boolean isLeftover(String name, Set<String> needed, Predicate<String> isSold) {
        String low = name.toLowerCase(Locale.ROOT);
        return !QuestSupplies.FOOD.contains(low) && !KEEP.matcher(low).find() && !needed.contains(singular(low))
                && isSold.test(name);
    }

    private static String singular(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("s$", "");
    }

    /** With the bank open. False when there was nothing to bank. */
    static boolean bank(QuestHelper quest) {
        Set<Integer> ids = new HashSet<>();
        Set<String> names = new HashSet<>();
        needs(quest, ids, names);
        Set<String> extra = of(Rs2Inventory.all(), ids, names, n -> Microbot.getItemManager().search(n).stream()
                .anyMatch(i -> i.getName().equalsIgnoreCase(n)));
        if (extra.isEmpty()) {
            return false;
        }
        log.info("Quest helper: the bag is full, so banking what is left over: {}", String.join(", ", extra));
        for (String name : extra) {
            Rs2Bank.depositAll(name, true);
            sleepUntil(() -> !Rs2Inventory.hasItem(name, true), 1_800);
        }
        return true;
    }

    /** Everything the quest ever asks for, not only at this step. */
    static void needs(QuestHelper quest, Set<Integer> ids, Set<String> names) {
        for (Class<?> c = quest.getClass(); c != null && c != QuestHelper.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                try {
                    f.setAccessible(true);
                    Object value = f.get(quest);
                    for (Object o : value instanceof Collection ? (Collection<?>) value : value == null ? List.of() : List.of(value)) {
                        add(o, ids, names);
                    }
                } catch (IllegalAccessException | RuntimeException e) {
                    log.debug("Could not read {}", f.getName());
                }
            }
        }
        for (List<ItemRequirement> list : new List[]{quest.getItemRequirements(), quest.getItemRecommended()}) {
            if (list != null) {
                list.forEach(i -> add(i, ids, names));
            }
        }
    }

    private static void add(Object o, Set<Integer> ids, Set<String> names) {
        if (o instanceof ItemRequirement) {
            ItemRequirement item = (ItemRequirement) o;
            ids.addAll(item.getAllIds());
            if (item.getName() != null) {
                names.add(singular(item.getName()));
            }
        }
    }
}
