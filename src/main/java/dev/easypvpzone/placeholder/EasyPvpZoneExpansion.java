package dev.easypvpzone.placeholder;

import dev.easypvpzone.EasyPvpZonePlugin;
import dev.easypvpzone.model.Zone;
import dev.easypvpzone.util.DurationFormatter;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Optional PlaceholderAPI expansion. Identifier: epz, for example %epz_kills%. */
public final class EasyPvpZoneExpansion extends PlaceholderExpansion {
    private final EasyPvpZonePlugin plugin;
    private final Map<UUID, String> playerNames = new HashMap<>();

    public EasyPvpZoneExpansion(EasyPvpZonePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "epz";
    }

    @Override
    public String getAuthor() {
        return String.join(", ", plugin.getDescription().getAuthors());
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer offlinePlayer, String rawParams) {
        String params = rawParams.toLowerCase(Locale.ROOT);
        if (params.equals("total_kills"))
            return String.valueOf(
                    plugin.stats().all().stream().mapToLong(stats -> stats.kills).sum());
        if (params.equals("total_players"))
            return String.valueOf(plugin.getServer().getOnlinePlayers().size());
        if (params.equals("active_zones"))
            return String.valueOf(plugin.players().activeZoneCount());
        String leaderboard = leaderboard(params);
        if (leaderboard != null) return leaderboard;
        int zoneSeparator = params.indexOf('.');
        if (zoneSeparator > 0) {
            Zone requestedZone =
                    plugin.zones().get(params.substring(0, zoneSeparator)).orElse(null);
            if (requestedZone != null)
                return zoneValue(requestedZone, params.substring(zoneSeparator + 1), offlinePlayer);
        }
        if (offlinePlayer == null) return "";
        var stats = plugin.stats().get(offlinePlayer.getUniqueId());
        Player player = offlinePlayer.getPlayer();
        Zone zone = player == null ? null : plugin.players().zone(player).orElse(null);
        return switch (params) {
            case "player" -> offlinePlayer.getName() == null ? "" : offlinePlayer.getName();
            case "status" -> zone == null ? "safe" : "pvp";
            case "zone", "zone_name" -> zone == null ? "none" : zone.id();
            case "in_pvp" -> String.valueOf(zone != null);
            case "kills" -> String.valueOf(stats.kills);
            case "deaths" -> String.valueOf(stats.deaths);
            case "assists", "assistance" -> String.valueOf(stats.assists);
            case "kdr" -> String.format(Locale.ROOT, "%.2f", stats.kdr());
            case "streak" -> String.valueOf(stats.streak);
            case "streak_max", "best_streak" -> String.valueOf(stats.maxStreak);
            case "pvp_time" -> DurationFormatter.formatMillis(stats.pvpMillis);
            case "pvp_time_seconds" -> String.valueOf(stats.pvpMillis / 1000);
            case "arrow_cooldown" ->
                    player == null
                            ? "0"
                            : String.valueOf(plugin.players().arrowCooldownSeconds(player));
            case "zone_players" ->
                    zone == null
                            ? "0"
                            : String.valueOf(
                                    plugin.getServer().getOnlinePlayers().stream()
                                            .filter(current ->
                                                    plugin.players()
                                                            .zone(current)
                                                            .map(currentZone ->
                                                                    currentZone
                                                                            .id()
                                                                            .equals(zone.id()))
                                                            .orElse(false))
                                            .count());
            case "currentkit" ->
                    player == null ? "none" : plugin.players().currentKit(player).orElse("none");
            default -> null;
        };
    }

    private String zoneValue(Zone zone, String field, OfflinePlayer player) {
        return switch (field) {
            case "name" -> zone.id();
            case "currentkit" -> zone.kitName() == null ? "none" : zone.kitName();
            case "nextkit" -> zone.nextKitName() == null ? "none" : zone.nextKitName();
            case "nextkittime" ->
                    DurationFormatter.formatMillis(plugin.kitRotation().millisUntilNextRotation());
            case "nextkittime_seconds" ->
                    String.valueOf(plugin.kitRotation().secondsUntilNextRotation());
            case "players" ->
                    String.valueOf(
                            plugin.getServer().getOnlinePlayers().stream()
                                    .filter(current ->
                                            plugin.players()
                                                    .zone(current)
                                                    .map(currentZone ->
                                                            currentZone.id().equals(zone.id()))
                                                    .orElse(false))
                                    .count());
            case "streak" ->
                    player == null
                            ? "0"
                            : String.valueOf(plugin.stats().get(player.getUniqueId()).streak);
            default -> null;
        };
    }

    private String leaderboard(String params) {
        String[] parts = params.split("_");
        if (parts.length != 5 || !parts[0].equals("stats") || !parts[1].equals("top")) return null;
        String output = parts[2];
        if (!output.equals("name") && !output.equals("number") && !output.equals("score"))
            return null;
        String metric;
        int rank;
        try {
            if (parts[3].matches("\\d+")) {
                rank = Integer.parseInt(parts[3]);
                metric = parts[4];
            } else {
                metric = parts[3];
                rank = Integer.parseInt(parts[4]);
            }
        } catch (NumberFormatException ignored) {
            return null;
        }
        return plugin.stats()
                .top(metric, rank)
                .map(result ->
                        output.equals("name")
                                ? playerName(result.uuid())
                                : String.valueOf(result.value()))
                .orElse("");
    }

    private String playerName(UUID uuid) {
        return playerNames.computeIfAbsent(
                uuid,
                id -> {
                    String name = Bukkit.getOfflinePlayer(id).getName();
                    return name == null ? id.toString() : name;
                });
    }
}
