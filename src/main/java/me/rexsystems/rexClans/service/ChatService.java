package me.rexsystems.rexClans.service;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.ClanMember;
import me.rexsystems.rexClans.util.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Clan chat, ally chat and staff spy. */
public final class ChatService {

    public enum Channel {
        PUBLIC,
        CLAN,
        ALLY
    }

    private final RexClans plugin;
    private final Map<UUID, Channel> modes = new ConcurrentHashMap<>();
    private final Set<UUID> spies = ConcurrentHashMap.newKeySet();

    public ChatService(RexClans plugin) {
        this.plugin = plugin;
    }

    public Channel mode(UUID player) {
        return modes.getOrDefault(player, Channel.PUBLIC);
    }

    public void mode(UUID player, Channel channel) {
        if (channel == null || channel == Channel.PUBLIC) {
            modes.remove(player);
        } else {
            modes.put(player, channel);
        }
    }

    public boolean toggleSpy(UUID player) {
        if (!spies.remove(player)) {
            spies.add(player);
            return true;
        }
        return false;
    }

    public boolean spying(UUID player) {
        return spies.contains(player);
    }

    public void forget(UUID player) {
        modes.remove(player);
    }

    /** Sends a message to the sender's clan (or clan plus allies). Safe from the async chat thread. */
    public boolean send(Player sender, Channel channel, Component message) {
        Clan clan = plugin.clans().clanOf(sender);
        if (clan == null) {
            plugin.messages().send(sender, "not-in-clan");
            modes.remove(sender.getUniqueId());
            return false;
        }
        Settings settings = plugin.settings();
        ClanMember member = clan.member(sender.getUniqueId());
        Messages.Raw raw = Messages.raw()
                .put("role", plugin.format().roleDisplay(clan, member))
                .put("tag", plugin.format().tag(clan));
        String format = channel == Channel.ALLY ? settings.allyChatFormat : settings.clanChatFormat;
        Component line = Messages.formatWithComponent(format, "message", message, raw,
                "player", sender.getName(), "clan", clan.name());

        Set<Player> receivers = new LinkedHashSet<>(plugin.clans().online(clan));
        if (channel == Channel.ALLY) {
            for (UUID allyId : clan.allies()) {
                Clan ally = plugin.clans().get(allyId);
                if (ally != null && ally.isAlly(clan.id())) {
                    receivers.addAll(plugin.clans().online(ally));
                }
            }
        }
        for (Player receiver : receivers) {
            receiver.sendMessage(line);
        }
        Component spy = Messages.formatWithComponent(settings.spyFormat, "message", message, raw,
                "player", sender.getName(), "clan", clan.name(),
                "channel", channel == Channel.ALLY ? "ally" : "clan");
        for (UUID spyId : spies) {
            Player spyPlayer = Bukkit.getPlayer(spyId);
            if (spyPlayer != null && !receivers.contains(spyPlayer)) {
                spyPlayer.sendMessage(spy);
            }
        }
        if (settings.chatLogToConsole) {
            Bukkit.getConsoleSender().sendMessage(spy);
        }
        return true;
    }
}
