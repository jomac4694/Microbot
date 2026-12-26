package net.runelite.client.plugins.microbot.campfire;

import com.google.inject.Provides;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;

import javax.inject.Inject;
import java.awt.*;

/**
 * StickToTheScript's GE Firemaker 1.0.3 from the Microbot Hub (BSD 2-Clause, (c) 2025 chsami), which does the burning
 * and banking. Ours: the best logs for the level, a level to stop at, and no waiting for logs that are gone.
 */
@PluginDescriptor(
	name = PluginDescriptor.Default + "Campfire",
    authors = {"StickToTheScript"},
	version = GEFiremakerPlugin.version,
	description = "GE Firemaker, which picks the logs for your level by itself and stops at the level you set",
	tags = {"firemaking", "campfire", "grand", "exchange", "ge"},
	enabledByDefault = false
)

@Slf4j
public class GEFiremakerPlugin extends Plugin {
	static final String version = "1.0.3";
    @Inject
    private GEFiremakerConfig config;
    @Inject
    private OverlayManager overlayManager;
    @Inject
    private GEFiremakerOverlay overlay;

    @Inject
    GEFiremakerScript script;

    @Provides
    GEFiremakerConfig provideConfig(ConfigManager configManager) {
        return configManager.getConfig(GEFiremakerConfig.class);
    }

    @Override
    protected void startUp() throws AWTException {
        if (overlayManager != null) {
            overlayManager.add(overlay);
        }

        script.run(config);
    }

    protected void shutDown() {
        script.shutdown();
        overlayManager.remove(overlay);
    }
}
