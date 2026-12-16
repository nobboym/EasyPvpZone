package dev.easypvpzone.service;

import dev.easypvpzone.EasyPvpZonePlugin;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.ToLongFunction;

public final class StatsService {
    private final EasyPvpZonePlugin plugin;
    private final File file;
    private final Map<UUID, Stats> data = new HashMap<>();
    private final Map<String, List<RankedStats>> leaderboardCache = new HashMap<>();
    private long leaderboardCacheUntil;

    public StatsService(EasyPvpZonePlugin plugin) {
        this.plugin = plugin;
        file = new File(plugin.getDataFolder(), "stats.yml");
        load();
    }

    public Stats get(UUID uuid) {
        return data.computeIfAbsent(uuid, ignored -> new Stats());
    }

    public Collection<Stats> all() {
        return data.values();
    }

    public void kill(Player player) {
        Stats stats = get(player.getUniqueId());
        stats.kills++;
        stats.streak++;
        stats.maxStreak = Math.max(stats.maxStreak, stats.streak);
        invalidateLeaderboardCache();
    }

    public void death(Player player) {
        Stats stats = get(player.getUniqueId());
        stats.deaths++;
        stats.streak = 0;
        invalidateLeaderboardCache();
    }

    public void assist(Player player) {
        get(player.getUniqueId()).assists++;
        invalidateLeaderboardCache();
    }

    public void addPvpTime(Player player, long millis) {
        get(player.getUniqueId()).pvpMillis += millis;
        invalidateLeaderboardCache();
    }

    public Optional<RankedStats> top(String metric, int rank) {
        if (rank < 1) return Optional.empty();
        ToLongFunction<Stats> value = metric(metric);
        if (value == null) return Optional.empty();
        if (System.currentTimeMillis() >= leaderboardCacheUntil) {
            leaderboardCache.clear();
            leaderboardCacheUntil = System.currentTimeMillis() + 5_000;
        }
        List<RankedStats> ranking =
                leaderboardCache.computeIfAbsent(
                        metric.toLowerCase(java.util.Locale.ROOT),
                        ignored ->
                                data.entrySet().stream()
                                        .map(entry ->
                                                new RankedStats(
                                                        entry.getKey(),
                                                        entry.getValue(),
                                                        value.applyAsLong(entry.getValue())))
                                        .sorted(
                                                Comparator.comparingLong(RankedStats::value)
                                                        .reversed()
                                                        .thenComparing(
                                                                result -> result.uuid().toString()))
                                        .toList());
        return rank > ranking.size() ? Optional.empty() : Optional.of(ranking.get(rank - 1));
    }

    public void load() {
        data.clear();
        invalidateLeaderboardCache();
        if (plugin.storage().isMySql()) {
            try {
                Map<UUID, StorageService.StatsRow> databaseStats = plugin.storage().loadStats();
                if (!databaseStats.isEmpty()) {
                    databaseStats.forEach((uuid, stats) ->
                            data.put(
                                    uuid,
                                    new Stats(
                                            stats.kills(),
                                            stats.deaths(),
                                            stats.assists(),
                                            stats.streak(),
                                            stats.maxStreak(),
                                            stats.pvpMillis())));
                    return;
                }
            } catch (Exception exception) {
                plugin.getLogger()
                        .warning(
                                "Could not load statistics from MySQL. Using YAML: "
                                        + exception.getMessage());
            }
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        for (String raw : config.getKeys(false))
            try {
                UUID uuid = UUID.fromString(raw);
                data.put(
                        uuid,
                        new Stats(
                                config.getLong(raw + ".kills"),
                                config.getLong(raw + ".deaths"),
                                config.getLong(raw + ".assists"),
                                config.getLong(raw + ".streak"),
                                config.getLong(raw + ".max-streak"),
                                config.getLong(raw + ".pvp-millis")));
            } catch (IllegalArgumentException ignored) {
            }
        if (plugin.storage().isMySql() && !data.isEmpty()) save();
    }

    public void save() {
        YamlConfiguration config = new YamlConfiguration();
        data.forEach((uuid, s) -> {
            String key = uuid.toString();
            config.set(key + ".kills", s.kills);
            config.set(key + ".deaths", s.deaths);
            config.set(key + ".assists", s.assists);
            config.set(key + ".streak", s.streak);
            config.set(key + ".max-streak", s.maxStreak);
            config.set(key + ".pvp-millis", s.pvpMillis);
        });
        try {
            config.save(file);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not save stats.yml", exception);
        }
        if (plugin.storage().isMySql()) {
            try {
                plugin.storage().saveStats(data);
            } catch (Exception exception) {
                plugin.getLogger()
                        .warning(
                                "Could not save statistics to MySQL. YAML backup was saved: "
                                        + exception.getMessage());
            }
        }
    }

    public static final class Stats {
        public long kills, deaths, assists, streak, maxStreak, pvpMillis;

        private Stats() {}

        private Stats(
                long kills,
                long deaths,
                long assists,
                long streak,
                long maxStreak,
                long pvpMillis) {
            this.kills = kills;
            this.deaths = deaths;
            this.assists = assists;
            this.streak = streak;
            this.maxStreak = maxStreak;
            this.pvpMillis = pvpMillis;
        }

        public double kdr() {
            return deaths == 0 ? kills : (double) kills / deaths;
        }
    }

    public record RankedStats(UUID uuid, Stats stats, long value) {}

    private ToLongFunction<Stats> metric(String raw) {
        return switch (raw.toLowerCase(java.util.Locale.ROOT)) {
            case "kill", "kills" -> stats -> stats.kills;
            case "death", "deaths" -> stats -> stats.deaths;
            case "assist", "assists", "assistance" -> stats -> stats.assists;
            case "streak" -> stats -> stats.streak;
            case "maxstreak", "max_streak", "beststreak", "best_streak" -> stats -> stats.maxStreak;
            case "time", "playtime", "pvp_time" -> stats -> stats.pvpMillis;
            default -> null;
        };
    }

    private void invalidateLeaderboardCache() {
        leaderboardCache.clear();
        leaderboardCacheUntil = 0;
    }
}
