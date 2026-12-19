package me.rexsystems.rexClans.service;

import me.clip.placeholderapi.PlaceholderAPI;
import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.Relation;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Locale;

/** Decides whether friendly fire protection blocks damage between two players. */
public final class ProtectionService {

    private final RexClans plugin;
    private boolean papi;

    public ProtectionService(RexClans plugin) {
        this.plugin = plugin;
    }

    public void refresh() {
        papi = Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI");
    }

    public boolean isProtected(Player attacker, Player victim) {
        Settings settings = plugin.settings();
        Clan attackerClan = plugin.clans().clanOf(attacker);
        if (attackerClan == null) {
            return false;
        }
        Clan victimClan = plugin.clans().clanOf(victim);
        Relation relation = plugin.clans().relation(attackerClan, victimClan);
        boolean candidate = switch (relation) {
            case MEMBER -> !attackerClan.friendlyFire();
            case ALLY -> settings.protectAllies && !(attackerClan.allyFriendlyFire() && victimClan.allyFriendlyFire());
            default -> false;
        };
        if (!candidate) {
            return false;
        }
        if (!settings.bypassWorlds.isEmpty()
                && settings.bypassWorlds.contains(victim.getWorld().getName().toLowerCase(Locale.ROOT))) {
            return false;
        }
        return !bypassedByPlaceholder(settings, attacker, victim);
    }

    /** For example %rexduels_in_duel%: two clan mates in a duel can still fight. */
    private boolean bypassedByPlaceholder(Settings settings, Player attacker, Player victim) {
        if (!papi || settings.bypassPlaceholders.isEmpty()) {
            return false;
        }
        for (String placeholder : settings.bypassPlaceholders) {
            if (placeholder == null || placeholder.isBlank()) {
                continue;
            }
            try {
                if (truthy(PlaceholderAPI.setPlaceholders(attacker, placeholder))
                        && truthy(PlaceholderAPI.setPlaceholders(victim, placeholder))) {
                    return true;
                }
            } catch (RuntimeException ignored) {
            }
        }
        return false;
    }

    private static boolean truthy(String value) {
        if (value == null) {
            return false;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        return normalized.equals("true") || normalized.equals("yes") || normalized.equals("1");
    }

    /** Same rule by UUID, for the API. Players must be online. */
    public boolean isProtected(java.util.UUID attacker, java.util.UUID victim) {
        Player a = Bukkit.getPlayer(attacker);
        Player b = Bukkit.getPlayer(victim);
        return a != null && b != null && isProtected(a, b);
    }
}
