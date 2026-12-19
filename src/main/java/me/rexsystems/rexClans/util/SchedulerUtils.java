package me.rexsystems.rexClans.util;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.plugin.Plugin;

public final class SchedulerUtils {

    private static final boolean FOLIA = classExists("io.papermc.paper.threadedregions.RegionizedServer");

    private SchedulerUtils() {
    }

    public static boolean isFolia() {
        return FOLIA;
    }

    public static ScheduledTask runSyncTimer(Plugin plugin, Runnable task, long delayTicks, long periodTicks) {
        return Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, scheduledTask -> task.run(),
                Math.max(1L, delayTicks), Math.max(1L, periodTicks));
    }

    private static boolean classExists(String name) {
        try {
            Class.forName(name);
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }

    public static void runSync(Plugin plugin, Runnable task) {
        if (plugin == null || task == null) {
            return;
        }
        Bukkit.getGlobalRegionScheduler().run(plugin, scheduledTask -> task.run());
    }

    public static void runSyncLater(Plugin plugin, Runnable task, long delayTicks) {
        if (plugin == null || task == null) {
            return;
        }
        long delay = Math.max(1L, delayTicks);
        Bukkit.getGlobalRegionScheduler().runDelayed(plugin, scheduledTask -> task.run(), delay);
    }

    public static void runAtLocation(Plugin plugin, Location location, Runnable task) {
        if (location == null || location.getWorld() == null) {
            runSync(plugin, task);
            return;
        }
        Bukkit.getRegionScheduler().run(plugin, location, scheduledTask -> task.run());
    }

    public static void runForPlayer(Plugin plugin, Player player, Runnable task) {
        runForPlayer(plugin, player, task, null);
    }

    public static void runForPlayer(Plugin plugin, Player player, Runnable task, Runnable retired) {
        if (player == null || task == null || plugin == null) {
            return;
        }
        player.getScheduler().run(plugin, scheduledTask -> task.run(), retired);
    }

    public static void runForPlayerLater(Plugin plugin, Player player, Runnable task, long delayTicks) {
        if (player == null || task == null || plugin == null) {
            return;
        }
        long delay = Math.max(1L, delayTicks);
        player.getScheduler().runDelayed(plugin, scheduledTask -> task.run(), null, delay);
    }

    public static ScheduledTask runForPlayerTimer(Plugin plugin, Player player, Runnable task, long delayTicks,
                                                  long periodTicks) {
        if (player == null || task == null || plugin == null) {
            return null;
        }
        return player.getScheduler().runAtFixedRate(plugin, scheduledTask -> task.run(), null,
                Math.max(1L, delayTicks), Math.max(1L, periodTicks));
    }

    public static void runAsync(Plugin plugin, Runnable task) {
        if (plugin == null || task == null) {
            return;
        }
        Bukkit.getAsyncScheduler().runNow(plugin, scheduledTask -> task.run());
    }

    public static void runForEntity(Plugin plugin, Entity entity, Runnable task) {
        if (entity == null || task == null || plugin == null) {
            return;
        }
        entity.getScheduler().run(plugin, scheduledTask -> task.run(), null);
    }
}
