package me.rexsystems.rexClans.logic;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pending invites, join requests and ally requests. Each request is "from" one id to
 * another and is forgotten after its lifetime.
 */
public final class ExpiringRequests {

    public record Key(UUID from, UUID to) {
    }

    private final Map<Key, Long> expiry = new ConcurrentHashMap<>();

    public void add(UUID from, UUID to, long now, long lifetimeMillis) {
        expiry.put(new Key(from, to), now + Math.max(1000L, lifetimeMillis));
    }

    public boolean has(UUID from, UUID to, long now) {
        Long until = expiry.get(new Key(from, to));
        if (until == null) {
            return false;
        }
        if (until <= now) {
            expiry.remove(new Key(from, to));
            return false;
        }
        return true;
    }

    /** Removes the request and says whether it was there and still valid. */
    public boolean consume(UUID from, UUID to, long now) {
        Long until = expiry.remove(new Key(from, to));
        return until != null && until > now;
    }

    public void remove(UUID from, UUID to) {
        expiry.remove(new Key(from, to));
    }

    /** Every valid request sent to {@code to}. */
    public List<UUID> to(UUID to, long now) {
        List<UUID> list = new ArrayList<>();
        for (Map.Entry<Key, Long> entry : expiry.entrySet()) {
            if (entry.getKey().to().equals(to) && entry.getValue() > now) {
                list.add(entry.getKey().from());
            }
        }
        return list;
    }

    /** Every valid request sent by {@code from}. */
    public List<UUID> from(UUID from, long now) {
        List<UUID> list = new ArrayList<>();
        for (Map.Entry<Key, Long> entry : expiry.entrySet()) {
            if (entry.getKey().from().equals(from) && entry.getValue() > now) {
                list.add(entry.getKey().to());
            }
        }
        return list;
    }

    /** Drops everything to or from this id, for example when a clan is disbanded. */
    public void forget(UUID id) {
        expiry.keySet().removeIf(key -> key.from().equals(id) || key.to().equals(id));
    }

    public void purge(long now) {
        Iterator<Map.Entry<Key, Long>> iterator = expiry.entrySet().iterator();
        while (iterator.hasNext()) {
            if (iterator.next().getValue() <= now) {
                iterator.remove();
            }
        }
    }

    public int size() {
        return expiry.size();
    }
}
