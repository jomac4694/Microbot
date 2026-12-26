package net.runelite.client.plugins.microbot.campfire;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import net.runelite.api.gameval.ItemID;

public enum LogType {
    NORMAL_LOGS("Logs", ItemID.LOGS, 1),
    OAK_LOGS("Oak logs", ItemID.OAK_LOGS, 15),
    WILLOW_LOGS("Willow logs", ItemID.WILLOW_LOGS, 30),
    TEAK_LOGS("Teak logs", ItemID.TEAK_LOGS, 35),
    MAPLE_LOGS("Maple logs", ItemID.MAPLE_LOGS, 45),
    MAHOGANY_LOGS("Mahogany logs", ItemID.MAHOGANY_LOGS, 50),
    YEW_LOGS("Yew logs", ItemID.YEW_LOGS, 60),
    MAGIC_LOGS("Magic logs", ItemID.MAGIC_LOGS, 75),
    REDWOOD_LOGS("Redwood logs", ItemID.REDWOOD_LOGS, 90);

    private final String itemName;
    private final int itemId;
    private final int level;

    LogType(final String _itemName,
            final int _itemId, final int _level) {
        itemName = _itemName;
        itemId = _itemId;
        level = _level;
    }

    public String getLogName() {
        return itemName;
    }

    public int getLogID() {
        return itemId;
    }

    /** What this Firemaking level can burn, the best first. */
    static List<LogType> burnable(int level) {
        return Arrays.stream(values()).filter(l -> l.level <= level)
                .sorted(Comparator.comparingInt((LogType l) -> l.level).reversed()).collect(Collectors.toList());
    }
}
