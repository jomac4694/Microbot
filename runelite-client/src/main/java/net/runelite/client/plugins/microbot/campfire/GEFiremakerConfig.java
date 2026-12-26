package net.runelite.client.plugins.microbot.campfire;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigInformation;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;


@ConfigGroup("campfire")
@ConfigInformation("This plugin adds logs to campfires at the Grand Exchange.<br /><br />" + 
        "If the fire does not already exist, it will create it in the desired location that you select." +
        "For bugs or feature requests, contact me through Discord (@StickToTheScript).")
public interface GEFiremakerConfig extends Config {
    @ConfigSection(
            name = "Firemaking",
            description = "Firemaking Settings",
            position = 1
    )
    String firemakingSection = "Firemaking";

    @ConfigItem(
            keyName = "logType",
            name = "Log Type",
            description = "The type of logs to use, when not picked by level",
            position = 0,
            section = firemakingSection
    )
    default LogType sLogType()
    {
        return LogType.NORMAL_LOGS;
    }

    @ConfigItem(
            keyName = "location",
            name = "Desired Fire Location",
            description = "The desired location to build a fire if a fire does not exist",
            position = 1,
            section = firemakingSection
    )
    default GEWorkLocation sLocation()
    {
        return GEWorkLocation.NORTH_EAST;
    }

    @ConfigItem(
            keyName = "byLevel",
            name = "Best logs for my level",
            description = "Burn the best logs in the bank that your level allows, and move on to better ones by itself",
            position = 2,
            section = firemakingSection
    )
    default boolean byLevel()
    {
        return true;
    }

    @ConfigItem(
            keyName = "targetLevel",
            name = "Stop at level",
            description = "Switches itself off at this Firemaking level. 0 = never",
            position = 3,
            section = firemakingSection
    )
    default int targetLevel()
    {
        return 0;
    }

    @ConfigItem(
            keyName = "debug",
            name = "Debug",
            description = "Enable debug information",
            position = 4,
            section = firemakingSection
    )
    default boolean sDebug()
    {
        return false;
    }
}
