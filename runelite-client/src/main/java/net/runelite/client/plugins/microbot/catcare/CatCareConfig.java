package net.runelite.client.plugins.microbot.catcare;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup(CatCareConfig.GROUP)
public interface CatCareConfig extends Config {
    String GROUP = "catcare";

    @ConfigItem(
            keyName = "raise",
            name = "Raise the kitten now",
            description = "Stay here with the kitten from your bag until it is a grown cat. Only while no quest is played.",
            position = 0
    )
    default boolean raise() {
        return false;
    }
}
