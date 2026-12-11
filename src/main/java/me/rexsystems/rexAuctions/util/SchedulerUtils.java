package me.rexsystems.rexAuctions.util;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public final class SchedulerUtils {

    private SchedulerUtils() {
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

    public static void runAsync(Plugin plugin, Runnable task) {
        if (plugin == null || task == null) {
            return;
        }
        Bukkit.getAsyncScheduler().runNow(plugin, scheduledTask -> task.run());
    }

    public static void runAsyncTimer(Plugin plugin, Runnable task, long periodSeconds) {
        if (plugin == null || task == null) {
            return;
        }
        long period = Math.max(1L, periodSeconds);
        Bukkit.getAsyncScheduler().runAtFixedRate(plugin, scheduledTask -> task.run(), period, period,
                java.util.concurrent.TimeUnit.SECONDS);
    }

    public static void cancelAll(Plugin plugin) {
        if (plugin == null) {
            return;
        }
        Bukkit.getAsyncScheduler().cancelTasks(plugin);
        Bukkit.getGlobalRegionScheduler().cancelTasks(plugin);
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

    public static void runForEntity(Plugin plugin, Entity entity, Runnable task) {
        if (entity == null || task == null || plugin == null) {
            return;
        }
        entity.getScheduler().run(plugin, scheduledTask -> task.run(), null);
    }
}
