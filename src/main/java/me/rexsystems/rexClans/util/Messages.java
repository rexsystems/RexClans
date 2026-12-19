package me.rexsystems.rexClans.util;

import me.rexsystems.rexClans.config.Settings;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Sends configured messages. Values passed as pairs come from players (names,
 * descriptions) and are escaped. Values in a {@link Raw} map are trusted MiniMessage,
 * such as a validated clan tag or a role display name from config.
 */
public final class Messages {

    /** Trusted MiniMessage values, inserted without escaping. */
    public static final class Raw {
        private final Map<String, String> values = new HashMap<>();

        public Raw put(String key, String value) {
            values.put(key, value == null ? "" : value);
            return this;
        }

        Map<String, String> values() {
            return values;
        }

        /** Replaces this map's placeholders in {@code text}. */
        public String apply(String text) {
            String value = text == null ? "" : text;
            for (Map.Entry<String, String> entry : values.entrySet()) {
                value = value.replace("{" + entry.getKey() + "}", entry.getValue());
            }
            return value;
        }
    }

    private final Supplier<Settings> settings;

    public Messages(Supplier<Settings> settings) {
        this.settings = settings;
    }

    public static Raw raw() {
        return new Raw();
    }

    public Component component(String key, Raw raw, String... pairs) {
        String message = settings.get().message(key);
        if (message.isEmpty()) {
            return null;
        }
        return format(message, raw, pairs);
    }

    public static Component format(String message, Raw raw, String... pairs) {
        String value = message == null ? "" : message;
        if (pairs.length > 0) {
            Map<String, String> plain = new HashMap<>();
            for (int i = 0; i + 1 < pairs.length; i += 2) {
                plain.put(pairs[i], pairs[i + 1]);
            }
            value = TextParser.apply(value, plain);
        }
        if (raw != null) {
            for (Map.Entry<String, String> entry : raw.values().entrySet()) {
                value = value.replace("{" + entry.getKey() + "}", entry.getValue());
            }
        }
        return TextParser.parse(value);
    }

    /** Formats with one component placeholder, used for chat where the message is already a component. */
    public static Component formatWithComponent(String message, String componentKey, Component component,
                                                Raw raw, String... pairs) {
        String value = message == null ? "" : message;
        value = value.replace("{" + componentKey + "}", "<" + componentKey + ">");
        if (pairs.length > 0) {
            Map<String, String> plain = new HashMap<>();
            for (int i = 0; i + 1 < pairs.length; i += 2) {
                plain.put(pairs[i], pairs[i + 1]);
            }
            value = TextParser.apply(value, plain);
        }
        if (raw != null) {
            for (Map.Entry<String, String> entry : raw.values().entrySet()) {
                value = value.replace("{" + entry.getKey() + "}", entry.getValue());
            }
        }
        String normalized = TextParser.normalize(value);
        try {
            return MiniMessage.miniMessage().deserialize(normalized,
                    TagResolver.resolver(Placeholder.component(componentKey, component)));
        } catch (Exception ignored) {
            return Component.text(value);
        }
    }

    public void send(CommandSender sender, String key, String... pairs) {
        send(sender, key, null, pairs);
    }

    public void send(CommandSender sender, String key, Raw raw, String... pairs) {
        if (sender == null) {
            return;
        }
        Component component = component(key, raw, pairs);
        if (component != null) {
            sender.sendMessage(component);
        }
    }

    public void send(Collection<? extends Player> players, String key, Raw raw, String... pairs) {
        Component component = component(key, raw, pairs);
        if (component == null) {
            return;
        }
        for (Player player : players) {
            player.sendMessage(component);
        }
    }

    public void broadcast(String key, Raw raw, String... pairs) {
        Component component = component(key, raw, pairs);
        if (component == null) {
            return;
        }
        Bukkit.getServer().sendMessage(component);
    }
}
