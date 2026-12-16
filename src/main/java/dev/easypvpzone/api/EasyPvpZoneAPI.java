package dev.easypvpzone.api;

import dev.easypvpzone.EasyPvpZonePlugin;
import dev.easypvpzone.model.Zone;

import org.bukkit.entity.Player;

import java.util.Optional;

public final class EasyPvpZoneAPI {
    private static EasyPvpZonePlugin plugin;

    private EasyPvpZoneAPI() {}

    public static void initialize(EasyPvpZonePlugin instance) {
        plugin = instance;
    }

    public static boolean isInZone(Player player) {
        return requirePlugin().players().isActive(player);
    }

    public static Optional<Zone> getZone(Player player) {
        return requirePlugin().players().zone(player);
    }

    public static Optional<Zone> getZone(String zoneId) {
        return requirePlugin().zones().get(zoneId);
    }

    /** Returns the kit actually applied to this player, including fallback kits. */
    public static Optional<String> getCurrentKit(Player player) {
        return requirePlugin().players().currentKit(player);
    }

    public static Optional<String> getCurrentKit(String zoneId) {
        return getZone(zoneId).map(Zone::kitName);
    }

    public static Optional<String> getNextKit(String zoneId) {
        return getZone(zoneId).map(Zone::nextKitName);
    }

    public static long getNextKitChangeSeconds() {
        return requirePlugin().kitRotation().secondsUntilNextRotation();
    }

    public static long getKills(Player player) {
        return requirePlugin().stats().get(player.getUniqueId()).kills;
    }

    public static long getDeaths(Player player) {
        return requirePlugin().stats().get(player.getUniqueId()).deaths;
    }

    public static long getStreak(Player player) {
        return requirePlugin().stats().get(player.getUniqueId()).streak;
    }

    private static EasyPvpZonePlugin requirePlugin() {
        if (plugin == null) throw new IllegalStateException("EasyPvpZone is not enabled");
        return plugin;
    }
}
