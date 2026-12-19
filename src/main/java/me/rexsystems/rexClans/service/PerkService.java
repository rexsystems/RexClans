package me.rexsystems.rexClans.service;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.util.SchedulerUtils;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Locale;

/** Gives clan members the potion effects their clan level unlocked. */
public final class PerkService {

    private final RexClans plugin;

    public PerkService(RexClans plugin) {
        this.plugin = plugin;
    }

    public void tick() {
        Settings settings = plugin.settings();
        if (!settings.perksEnabled || settings.perks.isEmpty()) {
            return;
        }
        int duration = settings.perksIntervalSeconds * 20 + 60;
        for (Clan clan : plugin.clans().all()) {
            int level = plugin.clans().level(clan);
            for (Player player : plugin.clans().online(clan)) {
                SchedulerUtils.runForPlayer(plugin, player, () -> apply(player, settings, level, duration));
            }
        }
    }

    private void apply(Player player, Settings settings, int level, int duration) {
        String world = player.getWorld().getName().toLowerCase(Locale.ROOT);
        for (Settings.Perk perk : settings.perks) {
            if (level < perk.level()) {
                continue;
            }
            if (!perk.worlds().isEmpty() && !perk.worlds().contains(world)) {
                continue;
            }
            PotionEffectType type = effect(perk.effect());
            if (type == null) {
                continue;
            }
            PotionEffect current = player.getPotionEffect(type);
            if (current != null && (current.getAmplifier() > perk.amplifier()
                    || (current.getAmplifier() == perk.amplifier() && current.getDuration() > duration))) {
                continue; // never weaken a stronger or longer effect from somewhere else
            }
            player.addPotionEffect(new PotionEffect(type, duration, perk.amplifier(), true, false, true));
        }
    }

    private static PotionEffectType effect(String name) {
        try {
            String key = name.toLowerCase(Locale.ROOT).trim();
            NamespacedKey namespaced = key.contains(":") ? NamespacedKey.fromString(key) : NamespacedKey.minecraft(key);
            return namespaced == null ? null : Registry.EFFECT.get(namespaced);
        } catch (RuntimeException ignored) {
            return null;
        }
    }
}
