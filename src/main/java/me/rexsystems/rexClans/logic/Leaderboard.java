package me.rexsystems.rexClans.logic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** A sorted copy of every clan for each metric. Rebuilt on a timer and read from anywhere. */
public final class Leaderboard {

    public record Entry(int position, ClanSnapshot clan, double value) {
    }

    private final Map<TopMetric, List<Entry>> sorted = new EnumMap<>(TopMetric.class);
    private final Map<TopMetric, Map<UUID, Integer>> positions = new EnumMap<>(TopMetric.class);

    public Leaderboard(Collection<ClanSnapshot> clans, ScoreFormula formula) {
        for (TopMetric metric : TopMetric.values()) {
            List<ClanSnapshot> list = new ArrayList<>(clans);
            list.sort(Comparator.<ClanSnapshot>comparingDouble(clan -> formula.value(metric, clan)).reversed()
                    .thenComparing(ClanSnapshot::name, String.CASE_INSENSITIVE_ORDER));
            List<Entry> entries = new ArrayList<>(list.size());
            Map<UUID, Integer> index = new HashMap<>();
            for (int i = 0; i < list.size(); i++) {
                ClanSnapshot clan = list.get(i);
                entries.add(new Entry(i + 1, clan, formula.value(metric, clan)));
                index.put(clan.id(), i + 1);
            }
            sorted.put(metric, Collections.unmodifiableList(entries));
            positions.put(metric, index);
        }
    }

    public static Leaderboard empty() {
        return new Leaderboard(List.of(), new ScoreFormula(0, 0, 0, 0, 0, 0));
    }

    public List<Entry> top(TopMetric metric) {
        return sorted.getOrDefault(metric, List.of());
    }

    /** Position starting at 1, or null when the place is empty. */
    public Entry at(TopMetric metric, int position) {
        List<Entry> list = top(metric);
        if (position < 1 || position > list.size()) {
            return null;
        }
        return list.get(position - 1);
    }

    /** 0 when the clan is not ranked. */
    public int position(TopMetric metric, UUID clan) {
        Integer value = positions.getOrDefault(metric, Map.of()).get(clan);
        return value == null ? 0 : value;
    }
}
