package net.runelite.client.plugins.microbot.shortestpath;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** The game refuses this teleport until the player has been to Great Kourend. */
public class KourendTeleportVisitTest {
    @Test
    public void gamesNecklaceToWintertodtNeedsAVisitToKourend() {
        List<Transport> found = Transport.loadAllFromResources().values().stream().flatMap(Set::stream)
                .filter(t -> "Games necklace: Wintertodt Camp".equals(t.getDisplayInfo()))
                .collect(Collectors.toList());
        assertEquals(1, found.size());
        assertTrue(found.get(0).getVarbits().stream()
                .anyMatch(v -> v.getVarbitId() == VarbitID.ZEAH_PLAYERHASVISITED && v.matches(1) && !v.matches(0)));
    }
}
