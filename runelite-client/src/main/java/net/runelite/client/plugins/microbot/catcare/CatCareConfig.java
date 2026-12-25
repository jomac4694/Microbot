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
            description = "Let the kitten from your bag follow until it is a grown cat, while you stand still or train. Not used while Quest Helper plays.",
            position = 0
    )
    default boolean raise() {
        return false;
    }
}
