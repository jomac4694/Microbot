package net.runelite.client.plugins.microbot.shortestpath;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** The way down into the Lumbridge Swamp Caves needs a rope, which stays once it has been tied there. */
public class SwampCaveRopeTest {
    @Test
    public void theDarkHoleNeedsTheRope() {
        List<Transport> found = Transport.loadAllFromResources().values().stream().flatMap(Set::stream)
                .filter(t -> t.getObjectId() == 5947).collect(Collectors.toList());
        assertEquals(4, found.size());
        assertTrue(found.stream().allMatch(t -> t.getVarbits().stream()
                .anyMatch(v -> v.getVarbitId() == VarbitID.SWAMP_CAVES_ROPED_ENTRANCE && v.matches(1) && !v.matches(0))));
    }
}
