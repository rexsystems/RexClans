package me.rexsystems.rexClans.listener;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.logic.War;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.ClanMember;
import me.rexsystems.rexClans.model.ClanPermission;
import me.rexsystems.rexClans.util.SchedulerUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.List;
import java.util.UUID;

/** Keeps member names fresh, shows the clan MOTD and cleans up on quit. */
public final class PlayerListener implements Listener {

    private final RexClans plugin;

    public PlayerListener(RexClans plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Clan clan = plugin.clans().clanOf(player);
        if (clan == null) {
            List<UUID> invites = plugin.clans().invites.to(player.getUniqueId(), System.currentTimeMillis());
            if (!invites.isEmpty()) {
                Clan inviter = plugin.clans().get(invites.get(0));
                if (inviter != null) {
                    SchedulerUtils.runForPlayerLater(plugin, player, () -> plugin.messages().send(player,
                            "invite-reminder", "clan", inviter.name()), 40L);
                }
            }
            return;
        }
        ClanMember member = clan.member(player.getUniqueId());
        if (member != null) {
            if (!member.name().equals(player.getName())) {
                member.name(player.getName());
                clan.markDirty();
            }
            member.lastSeen(System.currentTimeMillis());
        }
        SchedulerUtils.runForPlayerLater(plugin, player, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (!clan.motd().isBlank()) {
                plugin.messages().send(player, "motd", "motd", clan.motd());
            }
            War war = plugin.wars().warOf(clan.id());
            if (war != null) {
                Clan enemy = plugin.clans().get(war.opponent(clan.id()));
                plugin.messages().send(player, "war-reminder", "enemy", enemy == null ? "?" : enemy.name(),
                        "score", war.score(clan.id()) + " - " + war.score(war.opponent(clan.id())));
            }
            if (member != null && plugin.settings().roles.has(clan, member, ClanPermission.INVITE)) {
                int requests = plugin.clans().joinRequests.to(clan.id(), System.currentTimeMillis()).size();
                if (requests > 0) {
                    plugin.messages().send(player, "requests-reminder", "amount", String.valueOf(requests));
                }
            }
        }, 40L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        plugin.homes().cancel(uuid, false);
        plugin.actions().forget(uuid);
        plugin.wars().forgetViewer(uuid);
        Clan clan = plugin.clans().clanOf(uuid);
        if (clan != null) {
            ClanMember member = clan.member(uuid);
            if (member != null) {
                member.lastSeen(System.currentTimeMillis());
                clan.markDirty();
            }
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        plugin.chests().closed(event.getPlayer(), event.getInventory());
    }
}
