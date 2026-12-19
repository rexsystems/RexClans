package me.rexsystems.rexClans.logic;

import me.rexsystems.rexClans.model.UpgradeType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class UpgradeTable {

    private final Map<UpgradeType, List<UpgradeTier>> tiers = new EnumMap<>(UpgradeType.class);

    public UpgradeTable(Map<UpgradeType, List<UpgradeTier>> source) {
        for (UpgradeType type : UpgradeType.values()) {
            List<UpgradeTier> list = source == null ? null : source.get(type);
            if (list == null || list.isEmpty()) {
                list = List.of(new UpgradeTier(defaultValue(type), 0D, 1));
            }
            tiers.put(type, Collections.unmodifiableList(new ArrayList<>(list)));
        }
    }

    public static double defaultValue(UpgradeType type) {
        return switch (type) {
            case MEMBERS -> 10;
            case HOMES -> 1;
            case CHEST -> 1;
            case ALLIES -> 2;
            case BANK -> 0;
            case XP_BOOST -> 0;
        };
    }

    public List<UpgradeTier> tiers(UpgradeType type) {
        return tiers.get(type);
    }

    public int maxTier(UpgradeType type) {
        return tiers.get(type).size() - 1;
    }

    public UpgradeTier tier(UpgradeType type, int index) {
        List<UpgradeTier> list = tiers.get(type);
        int clamped = Math.max(0, Math.min(index, list.size() - 1));
        return list.get(clamped);
    }

    public double value(UpgradeType type, int index) {
        return tier(type, index).value();
    }

    /** The next tier, or null when the upgrade is maxed. */
    public UpgradeTier next(UpgradeType type, int index) {
        List<UpgradeTier> list = tiers.get(type);
        return index + 1 < list.size() ? list.get(index + 1) : null;
    }
}
