package me.rexsystems.rexClans.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * Clan levels by total XP. Entry i is the total XP needed for level i+1, so the
 * first entry is always 0 (level 1).
 */
public final class LevelTable {

    private final long[] thresholds;

    public LevelTable(List<Long> required) {
        List<Long> clean = new ArrayList<>();
        clean.add(0L);
        long previous = 0L;
        if (required != null) {
            for (int i = 0; i < required.size(); i++) {
                Long value = required.get(i);
                if (value == null || (i == 0 && value == 0L)) {
                    continue;
                }
                if (value <= previous) {
                    continue;
                }
                clean.add(value);
                previous = value;
            }
        }
        thresholds = clean.stream().mapToLong(Long::longValue).toArray();
    }

    /** Builds a table where each level costs {@code base * growth^(level-2)} more XP than the last. */
    public static LevelTable curve(int maxLevel, long base, double growth) {
        List<Long> list = new ArrayList<>();
        list.add(0L);
        double step = Math.max(1L, base);
        long total = 0L;
        for (int level = 2; level <= Math.max(1, maxLevel); level++) {
            total += Math.round(step);
            list.add(total);
            step *= Math.max(1D, growth);
        }
        return new LevelTable(list);
    }

    public int maxLevel() {
        return thresholds.length;
    }

    public int levelFor(long xp) {
        int level = 1;
        for (int i = 1; i < thresholds.length; i++) {
            if (xp >= thresholds[i]) {
                level = i + 1;
            } else {
                break;
            }
        }
        return level;
    }

    /** Total XP needed to reach {@code level}. */
    public long xpFor(int level) {
        if (level <= 1) {
            return 0L;
        }
        int index = Math.min(level, thresholds.length) - 1;
        return thresholds[index];
    }

    /** XP still needed for the next level, 0 at max level. */
    public long remaining(long xp) {
        int level = levelFor(xp);
        if (level >= maxLevel()) {
            return 0L;
        }
        return Math.max(0L, xpFor(level + 1) - xp);
    }

    /** Progress inside the current level from 0 to 1. */
    public double progress(long xp) {
        int level = levelFor(xp);
        if (level >= maxLevel()) {
            return 1D;
        }
        long start = xpFor(level);
        long end = xpFor(level + 1);
        if (end <= start) {
            return 1D;
        }
        return Math.max(0D, Math.min(1D, (double) (xp - start) / (end - start)));
    }
}
