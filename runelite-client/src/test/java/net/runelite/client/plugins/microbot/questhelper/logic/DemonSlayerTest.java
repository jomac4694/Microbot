package net.runelite.client.plugins.microbot.questhelper.logic;

import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class DemonSlayerTest {
    @Test
    public void readsTheWordsAsTheGameNumbersThem() {
        // Seen in the game: 3, 2, 0, 4, 1 for "Purchai, Camerinthum, Carlem, Gabindo, Aber"
        String[] seen = {"Purchai", "Camerinthum", "Carlem", "Gabindo", "Aber"};
        int[] numbers = {3, 2, 0, 4, 1};
        for (int i = 0; i < seen.length; i++) {
            assertEquals(seen[i], DemonSlayer.word(numbers[i]));
        }
        assertNull(DemonSlayer.word(5));
    }

    @Test
    public void knowsTheMenuWithAndWithoutAMark() {
        assertTrue(DemonSlayer.isIncantation(List.of("Carlem", "Aber", "[3] Camerinthum", "Purchai", "Gabindo")));
        assertTrue(DemonSlayer.isIncantation(List.of("Carlem", "Aber", "Camerinthum", "Purchai", "Gabindo")));
        assertFalse(DemonSlayer.isIncantation(List.of("Yes.", "No.")));
        assertFalse(DemonSlayer.isIncantation(List.of()));
    }

    @Test
    public void countsFromTheFirstWordAgainWhenTheTalkStartsOver() {
        assertTrue(DemonSlayer.startsOver("Now what was that incantation again?"));
        assertTrue(DemonSlayer.startsOver("The vortex collapses. That was the wrong incantation."));
        assertFalse(DemonSlayer.startsOver("Carlem..."));
        assertFalse(DemonSlayer.startsOver(null));
    }
}
