package dev.easypvpzone.service;

import dev.easypvpzone.EasyPvpZonePlugin;

import org.bukkit.scheduler.BukkitTask;

/** Schedules ordered zone kit rotations without scanning players or worlds. */
public final class KitRotationService {
    private final EasyPvpZonePlugin plugin;
    private BukkitTask task;
    private long intervalMillis;
    private long nextRotationAt;

    public KitRotationService(EasyPvpZonePlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        if (task != null) task.cancel();
        task = null;
        boolean enabled = plugin.getConfig().getBoolean("kit-rotation.enabled", true);
        double minutes = plugin.getConfig().getDouble("kit-rotation.interval-minutes", 10.0);
        if (!enabled || minutes <= 0) {
            intervalMillis = 0;
            nextRotationAt = 0;
            return;
        }
        intervalMillis = Math.max(1_000, Math.round(minutes * 60_000));
        long ticks = Math.max(20, Math.round(minutes * 1_200));
        nextRotationAt = System.currentTimeMillis() + intervalMillis;
        task =
                plugin.getServer()
                        .getScheduler()
                        .runTaskTimer(
                                plugin,
                                () -> {
                                    plugin.zones().rotateKits();
                                    nextRotationAt = System.currentTimeMillis() + intervalMillis;
                                },
                                ticks,
                                ticks);
    }

    public long secondsUntilNextRotation() {
        return (long) Math.ceil(millisUntilNextRotation() / 1_000.0);
    }

    public long millisUntilNextRotation() {
        return nextRotationAt == 0 ? 0 : Math.max(0, nextRotationAt - System.currentTimeMillis());
    }

    public void stop() {
        if (task != null) task.cancel();
    }
}
