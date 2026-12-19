package me.rexsystems.rexClans.command;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.service.ChatService;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;

/** /cc and /ac: send one message, or toggle the channel when used without text. */
public final class ClanChatCommand implements TabExecutor {

    private final RexClans plugin;
    private final ChatService.Channel channel;

    public ClanChatCommand(RexClans plugin, ChatService.Channel channel) {
        this.plugin = plugin;
        this.channel = channel;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
                             @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "players-only");
            return true;
        }
        if (plugin.clans().clanOf(player) == null) {
            plugin.messages().send(player, "not-in-clan");
            return true;
        }
        if (args.length == 0) {
            ChatService.Channel next = plugin.chat().mode(player.getUniqueId()) == channel
                    ? ChatService.Channel.PUBLIC : channel;
            plugin.chat().mode(player.getUniqueId(), next);
            plugin.messages().send(player, "chat-mode-" + next.name().toLowerCase(Locale.ROOT));
            return true;
        }
        String text = String.join(" ", args).replace('§', ' ');
        plugin.chat().send(player, channel, Component.text(text));
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias,
                                      @NotNull String[] args) {
        return null;
    }
}
