package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.Random;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.NpcID;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class SheepHerderTest {
    private static final Herding.Ground GROUND = SheepHerder.ground();

    /** From where the wiki shows them, on the real map, with sheep that wander and don't always go the full way. */
    @Test
    public void everySheepReachesTheGate() {
        Herding herding = new Herding(GROUND, SheepHerder.GATE, SheepHerder.RANGE);
        int most = 0;
        int[][] sheep = {{2609, 3389}, {2620, 3368}, {2606, 3345}, {2569, 3383}};
        for (int[] at : sheep) {
            for (int seed = 0; seed < 25; seed++) {
                Random random = new Random(seed);
                WorldPoint animal = new WorldPoint(at[0], at[1], 0);
                WorldPoint player = animal;
                int prods = 0;
                while (herding.distanceLeft(animal) > Herding.NEAR) {
                    assertTrue("too many prods from " + at[0] + "," + at[1] + ", now at " + animal, ++prods < 60);
                    WorldPoint stand = herding.standFor(animal, player);
                    if (stand == null) { // the wiki: prod it again in a corner, and it goes to an open tile
                        int dx = random.nextInt(3) - 1, dy = random.nextInt(3) - 1;
                        animal = GROUND.canStep(animal.getX(), animal.getY(), dx, dy) ? animal.dx(dx).dy(dy) : animal;
                        continue;
                    }
                    player = stand;
                    int dx = animal.getX() - stand.getX(), dy = animal.getY() - stand.getY();
                    int far = 3 + random.nextInt(3);
                    for (int i = 0; i < far && GROUND.canStep(animal.getX(), animal.getY(), dx, dy); i++) {
                        animal = animal.dx(dx).dy(dy);
                    }
                    int wx = random.nextInt(3) - 1, wy = random.nextInt(3) - 1;
                    if (random.nextInt(4) == 0 && GROUND.canStep(animal.getX(), animal.getY(), wx, wy)) {
                        animal = animal.dx(wx).dy(wy);
                    }
                }
                most = Math.max(most, prods);
            }
        }
        assertTrue("needed " + most + " prods", most <= 45);
        System.out.println("HERD most prods " + most);
    }

    @Test
    public void theLastPushGoesTowardsTheGate() {
        Herding herding = new Herding(GROUND, SheepHerder.GATE, SheepHerder.RANGE);
        assertEquals(new WorldPoint(2593, 3362, 0), herding.standForLastPush(new WorldPoint(2594, 3362, 0), 1));
        assertEquals(new WorldPoint(2592, 3365, 0), herding.standForLastPush(new WorldPoint(2593, 3364, 0), 1));
    }

    @Test
    public void readsTheColourFromTheStep() {
        assertEquals(NpcID.HERDER_PLAGUESHEEP_3, SheepHerder.colourOf("Prod one of the blue sheep north west of the enclosure"));
        assertEquals(-1, SheepHerder.colourOf("Feed the sheep the sheep feed."));
    }
}
