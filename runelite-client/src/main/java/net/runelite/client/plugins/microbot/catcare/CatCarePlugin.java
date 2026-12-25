package net.runelite.client.plugins.microbot.catcare;

import com.google.inject.Provides;
import javax.inject.Inject;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameTick;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.Microbot;

/**
 * Raises a kitten: Recipe for Disaster's Evil Dave wants a grown cat. It feeds the kitten and plays with it at safe
 * moments only, lets it walk along on quests without fights, and keeps a grown cat from getting overgrown.
 * It is on for every account and does nothing without a cat.
 */
@PluginDescriptor(
        name = PluginDescriptor.Default + "Cat Care",
        description = "Feeds a kitten and plays with it at safe moments, until it is a grown cat",
        tags = {"cat", "kitten", "microbot", "evil dave"}
)
public class CatCarePlugin extends Plugin {
    @Inject
    private Client client;
    @Inject
    private CatCareConfig config;
    @Inject
    private CatCareScript script;
    @Inject
    private ConfigManager configManager;
    private String account;
    private String saved;

    @Provides
    CatCareConfig provideConfig(ConfigManager configManager) {
        return configManager.getConfig(CatCareConfig.class);
    }

    @Override
    protected void startUp() {
        CatCare.switchOn(true);
        account = null;
        Microbot.getBlockingEventManager().add(script);
        script.run(config);
    }

    @Override
    protected void shutDown() {
        CatCare.switchOn(false);
        Microbot.getBlockingEventManager().remove(script);
        script.shutdown();
    }

    @Subscribe
    public void onGameTick(GameTick event) {
        String now = configManager.getRSProfileKey();
        if (now != null && !now.equals(account)) { // every account has its own kitten
            account = now;
            CatCare.restore(configManager.getRSProfileConfiguration(CatCareConfig.GROUP, "timers"));
        }
        CatCare.tick(client.getFollower(), System.currentTimeMillis());
        String timers = CatCare.timers();
        if (account != null && client.getTickCount() % 25 == 0 && !timers.equals(saved)) {
            saved = timers;
            configManager.setRSProfileConfiguration(CatCareConfig.GROUP, "timers", timers);
        }
    }

    @Subscribe
    public void onChatMessage(ChatMessage event) {
        if (event.getType() == ChatMessageType.GAMEMESSAGE || event.getType() == ChatMessageType.SPAM
                || event.getType() == ChatMessageType.MESBOX) {
            CatCare.heard(event.getMessage());
        }
    }
}
