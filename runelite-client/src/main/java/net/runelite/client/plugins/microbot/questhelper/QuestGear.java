package net.runelite.client.plugins.microbot.questhelper;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.runelite.api.Skill;
import net.runelite.api.widgets.WidgetInfo;
import net.runelite.client.plugins.microbot.supplies.QuestSupplies;
import net.runelite.client.plugins.microbot.supplies.QuestSupplies.Strike;
import net.runelite.client.plugins.microbot.util.combat.Rs2Combat;
import net.runelite.client.plugins.microbot.util.equipment.Rs2Equipment;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.inventory.Rs2ItemModel;
import net.runelite.client.plugins.microbot.util.magic.Rs2CombatSpells;
import net.runelite.client.plugins.microbot.util.magic.Rs2Magic;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;

import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

/** Takes up the weapon a quest is fought with, before it starts. */
final class QuestGear {
    private static final Map<Strike, Rs2CombatSpells> SPELLS = Map.of(Strike.AIR, Rs2CombatSpells.WIND_STRIKE,
            Strike.WATER, Rs2CombatSpells.WATER_STRIKE, Strike.EARTH, Rs2CombatSpells.EARTH_STRIKE,
            Strike.FIRE, Rs2CombatSpells.FIRE_STRIKE);
    private static final int TRIES = 3;

    private QuestGear() {
    }

    /** The best strike there is a staff for: the bank and the exchange may not have had the best one. */
    static Strike strike(int magic, Set<String> held) {
        List<Strike> can = Arrays.stream(Strike.values()).filter(s -> s.level <= magic).collect(Collectors.toList());
        return can.stream().filter(s -> held.contains(s.staff.toLowerCase(Locale.ROOT))).findFirst().orElse(can.get(0));
    }

    /** Empty when it is ready, or else why it is not. */
    static String takeUp(String quest) {
        String low = quest.toLowerCase(Locale.ROOT);
        if (!QuestSupplies.MAGIC.contains(low)) {
            if (QuestSupplies.MELEE.contains(low)) {
                Rs2ItemModel blade = Rs2Inventory.get(i -> i.getName() != null && i.getName().endsWith(" scimitar"));
                if (blade != null) {
                    wield(blade.getName());
                }
            }
            // A staff left casting without runes in the bag never lands a hit
            if (Rs2Magic.getCurrentAutoCastSpell() != null) {
                Rs2Combat.setAttackStyle(WidgetInfo.COMBAT_STYLE_ONE);
                sleepUntil(() -> Rs2Magic.getCurrentAutoCastSpell() == null, 1_800);
            }
            return "";
        }
        Set<String> held = Stream.concat(Rs2Inventory.items(), Rs2Equipment.all()).map(Rs2ItemModel::getName)
                .filter(n -> n != null).map(n -> n.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        Strike best = strike(Rs2Player.getRealSkillLevel(Skill.MAGIC), held);
        wield(best.staff);
        Rs2CombatSpells spell = SPELLS.get(best);
        for (int i = 0; i < TRIES; i++) {
            if (Rs2Magic.getCurrentAutoCastSpell() == spell || Rs2Combat.setAutoCastSpell(spell, false)) {
                return "";
            }
        }
        return "could not set the staff to cast " + best.spell;
    }

    private static void wield(String name) {
        if (Rs2Inventory.hasItem(name, true)) {
            Rs2Inventory.wield(name);
            sleepUntil(() -> Rs2Equipment.isWearing(name), 1_800);
        }
    }
}
