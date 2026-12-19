package me.rexsystems.rexClans.service;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.model.Home;
import me.rexsystems.rexClans.util.SchedulerUtils;
import me.rexsystems.rexClans.util.Sounds;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Clan home teleports with a warmup that moving or taking damage cancels. */
public final class HomeService {

    private static final class Pending {
        final Location start;
        final ScheduledTask[] task = new ScheduledTask[1];
        volatile boolean cancelled;

        Pending(Location start) {
            this.start = start;
        }
    }

    private final RexClans plugin;
    private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();

    public HomeService(RexClans plugin) {
        this.plugin = plugin;
    }

    public long cooldownLeft(UUID player) {
        Long until = cooldowns.get(player);
        if (until == null) {
            return 0L;
        }
        long left = until - System.currentTimeMillis();
        return left <= 0L ? 0L : (left + 999L) / 1000L;
    }

    public static Location toLocation(Home home) {
        World world = Bukkit.getWorld(home.world());
        if (world == null) {
            return null;
        }
        return new Location(world, home.x(), home.y(), home.z(), home.yaw(), home.pitch());
    }

    public void teleport(Player player, Home home, boolean bypass) {
        Settings settings = plugin.settings();
        Location target = toLocation(home);
        if (target == null) {
            plugin.messages().send(player, "home-world-missing", "home", home.name());
            return;
        }
        if (!bypass) {
            long left = cooldownLeft(player.getUniqueId());
            if (left > 0) {
                plugin.messages().send(player, "home-cooldown", "time", String.valueOf(left));
                return;
            }
        }
        cancel(player.getUniqueId(), false);
        int warmup = bypass ? 0 : settings.homeWarmupSeconds;
        if (warmup <= 0) {
            go(player, target, home, bypass);
            return;
        }
        Pending request = new Pending(player.getLocation().clone());
        pending.put(player.getUniqueId(), request);
        plugin.messages().send(player, "home-warmup", "home", home.name(), "seconds", String.valueOf(warmup));
        long endsAt = System.currentTimeMillis() + warmup * 1000L;
        request.task[0] = SchedulerUtils.runForPlayerTimer(plugin, player, () -> {
            if (request.cancelled || !player.isOnline()) {
                stop(player.getUniqueId(), request);
                return;
            }
            if (settings.homeCancelOnMove && moved(request.start, player.getLocation())) {
                stop(player.getUniqueId(), request);
                plugin.messages().send(player, "home-cancelled-move");
                return;
            }
            if (System.currentTimeMillis() >= endsAt) {
                stop(player.getUniqueId(), request);
                go(player, target, home, false);
            }
        }, 5L, 5L);
    }

    private void go(Player player, Location target, Home home, boolean bypass) {
        if (!bypass) {
            cooldowns.put(player.getUniqueId(), System.currentTimeMillis() + plugin.settings().homeCooldownSeconds * 1000L);
        }
        player.teleportAsync(target, PlayerTeleportEvent.TeleportCause.PLUGIN).thenAccept(success -> {
            if (Boolean.TRUE.equals(success)) {
                SchedulerUtils.runForPlayer(plugin, player, () -> {
                    plugin.messages().send(player, "home-teleported", "home", home.name());
                    Sounds.play(player, plugin.settings(), "teleport");
                });
            }
        });
    }

    private void stop(UUID uuid, Pending request) {
        pending.remove(uuid, request);
        if (request.task[0] != null) {
            request.task[0].cancel();
        }
    }

    /** Called when the player takes damage or quits. */
    public void cancel(UUID uuid, boolean notify) {
        Pending request = pending.remove(uuid);
        if (request == null) {
            return;
        }
        request.cancelled = true;
        if (request.task[0] != null) {
            request.task[0].cancel();
        }
        if (notify) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                plugin.messages().send(player, "home-cancelled-damage");
            }
        }
    }

    public boolean waiting(UUID uuid) {
        return pending.containsKey(uuid);
    }

    private static boolean moved(Location from, Location to) {
        if (from.getWorld() == null || to.getWorld() == null || !from.getWorld().equals(to.getWorld())) {
            return true;
        }
        return from.distanceSquared(to) > 0.25D;
    }
}
