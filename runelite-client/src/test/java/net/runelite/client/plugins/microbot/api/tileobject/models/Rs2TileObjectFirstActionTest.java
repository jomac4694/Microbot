package net.runelite.client.plugins.microbot.api.tileobject.models;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class Rs2TileObjectFirstActionTest {
    @Test
    public void skipsAnEmptyFirstOption() {
        assertEquals(1, Rs2TileObjectModel.firstAction(new String[]{null, "Jump-across"}));
        assertEquals(0, Rs2TileObjectModel.firstAction(new String[]{"Open", "Pick-lock"}));
        assertEquals(0, Rs2TileObjectModel.firstAction(new String[]{null, null}));
        assertEquals(0, Rs2TileObjectModel.firstAction(null));
    }
}
