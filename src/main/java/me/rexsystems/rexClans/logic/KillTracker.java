package me.rexsystems.rexClans.logic;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stops kill farming: the same killer gets clan XP for the same victim only once per
 * cooldown. Stats still count every kill; only rewards are limited.
 */
public final class KillTracker {

    private record Pair(UUID killer, UUID victim) {
    }

    private final Map<Pair, Long> last = new ConcurrentHashMap<>();
    private volatile long cooldownMillis;

    public KillTracker(long cooldownMillis) {
        this.cooldownMillis = Math.max(0L, cooldownMillis);
    }

    public void cooldownMillis(long cooldownMillis) {
        this.cooldownMillis = Math.max(0L, cooldownMillis);
    }

    /** Records the kill and says whether it should give a reward. */
    public boolean reward(UUID killer, UUID victim, long now) {
        if (killer == null || victim == null || killer.equals(victim)) {
            return false;
        }
        if (cooldownMillis <= 0L) {
            return true;
        }
        Pair pair = new Pair(killer, victim);
        Long previous = last.get(pair);
        if (previous != null && now - previous < cooldownMillis) {
            return false;
        }
        last.put(pair, now);
        return true;
    }

    public void purge(long now) {
        Iterator<Map.Entry<Pair, Long>> iterator = last.entrySet().iterator();
        while (iterator.hasNext()) {
            if (now - iterator.next().getValue() >= cooldownMillis) {
                iterator.remove();
            }
        }
    }

    public int size() {
        return last.size();
    }
}
