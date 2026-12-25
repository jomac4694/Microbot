package net.runelite.client.plugins.microbot.questhelper.logic;

import net.runelite.client.plugins.microbot.questhelper.steps.QuestStep;
import net.runelite.client.plugins.microbot.questhelper.questhelpers.QuestHelper;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.questhelper.QuestHelperPlugin;

public abstract class BaseQuest implements IQuest {

    /** What Quest Helper wants done now, or "". */
    protected String stepText() {
        QuestHelper quest = getQuestHelperPlugin().getSelectedQuest();
        QuestStep current = quest == null ? null : quest.getCurrentStep();
        QuestStep step = current == null ? null : current.getActiveStep();
        return step == null || step.getText() == null ? "" : String.join(" ", step.getText());
    }

    protected QuestHelperPlugin getQuestHelperPlugin() {
        return (QuestHelperPlugin) Microbot.getPluginManager().getPlugins().stream().filter(x -> x instanceof QuestHelperPlugin).findFirst().orElse(null);
    }
}
