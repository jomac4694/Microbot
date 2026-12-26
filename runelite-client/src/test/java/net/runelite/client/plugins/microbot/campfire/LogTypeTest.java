package net.runelite.client.plugins.microbot.campfire;

import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class LogTypeTest {
    @Test
    public void picksTheBestLogsForTheLevel() {
        int[][] steps = {{1, 0}, {14, 0}, {15, 1}, {29, 1}, {30, 2}, {34, 2}, {35, 3}, {44, 3}, {45, 4}, {49, 4}, {50, 5}, {99, 8}};
        for (int[] s : steps) {
            assertEquals("level " + s[0], LogType.values()[s[1]], LogType.burnable(s[0]).get(0));
        }
    }

    @Test
    public void lesserLogsComeNext() {
        assertEquals(List.of(LogType.WILLOW_LOGS, LogType.OAK_LOGS, LogType.NORMAL_LOGS), LogType.burnable(31));
    }
}
