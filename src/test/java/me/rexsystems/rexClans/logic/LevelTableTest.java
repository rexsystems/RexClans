package me.rexsystems.rexClans.logic;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LevelTableTest {

    private final LevelTable table = new LevelTable(List.of(0L, 100L, 300L, 600L));

    @Test
    void levelsFollowThresholds() {
        assertEquals(4, table.maxLevel());
        assertEquals(1, table.levelFor(0));
        assertEquals(1, table.levelFor(99));
        assertEquals(2, table.levelFor(100));
        assertEquals(3, table.levelFor(599));
        assertEquals(4, table.levelFor(1_000_000));
    }

    @Test
    void remainingAndProgress() {
        assertEquals(50, table.remaining(250));
        assertEquals(0.75D, table.progress(250), 1.0E-9);
        assertEquals(0, table.remaining(600));
        assertEquals(1D, table.progress(700), 1.0E-9);
    }

    @Test
    void badEntriesAreSkipped() {
        LevelTable messy = new LevelTable(List.of(500L, 200L, 1000L));
        assertEquals(3, messy.maxLevel());
        assertEquals(500L, messy.xpFor(2));
        assertEquals(1000L, messy.xpFor(3));
    }

    @Test
    void curveGrows() {
        LevelTable curve = LevelTable.curve(5, 100, 2D);
        assertEquals(5, curve.maxLevel());
        assertEquals(100L, curve.xpFor(2));
        assertEquals(300L, curve.xpFor(3));
        assertEquals(700L, curve.xpFor(4));
        assertEquals(1500L, curve.xpFor(5));
    }
}
