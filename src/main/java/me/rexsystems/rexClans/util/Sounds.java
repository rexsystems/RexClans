package me.rexsystems.rexClans.util;

import me.rexsystems.rexClans.config.Settings;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.entity.Player;

import java.util.Locale;

public final class Sounds {

    private Sounds() {
    }

    public static void play(Player player, Settings settings, String key) {
        if (player == null) {
            return;
        }
        Settings.SoundSpec spec = settings.sounds.get(key);
        if (spec == null || !spec.enabled() || spec.sound().isBlank()) {
            return;
        }
        try {
            String name = spec.sound().toLowerCase(Locale.ROOT);
            Key soundKey = name.contains(":") ? Key.key(name) : Key.key("minecraft", name);
            player.playSound(Sound.sound(soundKey, Sound.Source.MASTER, spec.volume(), spec.pitch()));
        } catch (RuntimeException ignored) {
        }
    }
}
