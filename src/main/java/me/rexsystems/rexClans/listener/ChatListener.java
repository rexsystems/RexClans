package me.rexsystems.rexClans.listener;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.service.ChatService;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

/**
 * Sends chat to the clan or ally channel when the player toggled it, or when the
 * message starts with the quick prefix ("@hello" by default goes to the clan).
 * Listens to the older chat event on purpose: Paper fires it first, so cancelling it
 * here stops chat plugins that broadcast from that event as well as modern ones.
 */
@SuppressWarnings("deprecation")
public final class ChatListener implements Listener {

    private final RexClans plugin;

    public ChatListener(RexClans plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (plugin.clans().clanOf(player) == null) {
            return;
        }
        Settings settings = plugin.settings();
        String plain = event.getMessage();
        ChatService.Channel channel = null;
        Component message = Component.text(plain);
        String allyPrefix = settings.allyChatPrefix;
        String clanPrefix = settings.clanChatPrefix;
        if (!allyPrefix.isEmpty() && plain.startsWith(allyPrefix) && plain.length() > allyPrefix.length()) {
            channel = ChatService.Channel.ALLY;
            message = Component.text(plain.substring(allyPrefix.length()).trim());
        } else if (!clanPrefix.isEmpty() && plain.startsWith(clanPrefix) && plain.length() > clanPrefix.length()
                && !(allyPrefix.startsWith(clanPrefix) && plain.startsWith(allyPrefix))) {
            channel = ChatService.Channel.CLAN;
            message = Component.text(plain.substring(clanPrefix.length()).trim());
        } else {
            ChatService.Channel mode = plugin.chat().mode(player.getUniqueId());
            if (mode != ChatService.Channel.PUBLIC) {
                channel = mode;
            }
        }
        if (channel == null) {
            return;
        }
        event.setCancelled(true);
        plugin.chat().send(player, channel, message);
    }
}
