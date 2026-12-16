package dev.easypvpzone.service;

import dev.easypvpzone.EasyPvpZonePlugin;
import dev.easypvpzone.model.Zone;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Optional MySQL persistence. YAML remains a readable backup and fallback. */
public final class StorageService {
    private final EasyPvpZonePlugin plugin;
    private final String jdbcUrl;
    private final String username;
    private final String password;
    private final String zonesTable;
    private final String playersTable;
    private boolean mysql;

    public StorageService(EasyPvpZonePlugin plugin) {
        this.plugin = plugin;
        ConfigurationSection config = plugin.getConfig().getConfigurationSection("storage.mysql");
        String host = value(config, "host", "127.0.0.1");
        int port = config == null ? 3306 : config.getInt("port", 3306);
        String database = value(config, "database", "easypvpzone");
        username = value(config, "username", "root");
        password = value(config, "password", "");
        String prefix = tablePart(value(config, "table-prefix", "epz_"));
        zonesTable = prefix + tablePart(value(config, "tables.zones", "zones"));
        playersTable = prefix + tablePart(value(config, "tables.players", "players"));
        jdbcUrl =
                "jdbc:mysql://"
                        + host
                        + ":"
                        + port
                        + "/"
                        + database
                        + "?useSSL="
                        + (config != null && config.getBoolean("use-ssl", false))
                        + "&allowPublicKeyRetrieval=true&characterEncoding=utf8";
        mysql = plugin.getConfig().getString("storage.type", "YAML").equalsIgnoreCase("MYSQL");
        if (mysql) connect();
    }

    public boolean isMySql() {
        return mysql;
    }

    public Map<String, Zone> loadZones() throws SQLException {
        Map<String, Zone> zones = new LinkedHashMap<>();
        try (Connection connection = open();
                PreparedStatement statement =
                        connection.prepareStatement("SELECT id, data FROM `" + zonesTable + "`");
                ResultSet results = statement.executeQuery()) {
            while (results.next()) {
                YamlConfiguration data = new YamlConfiguration();
                try {
                    data.loadFromString(results.getString("data"));
                } catch (InvalidConfigurationException exception) {
                    throw new SQLException(
                            "Invalid zone data for " + results.getString("id"), exception);
                }
                Zone zone =
                        Zone.load(results.getString("id"), data.getConfigurationSection("zone"));
                zones.put(zone.id(), zone);
            }
        }
        return zones;
    }

    public void saveZones(Iterable<Zone> zones) throws SQLException {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try (Statement delete = connection.createStatement();
                    PreparedStatement insert =
                            connection.prepareStatement(
                                    "INSERT INTO `" + zonesTable + "` (id, data) VALUES (?, ?)")) {
                delete.executeUpdate("DELETE FROM `" + zonesTable + "`");
                for (Zone zone : zones) {
                    YamlConfiguration data = new YamlConfiguration();
                    zone.save(data.createSection("zone"));
                    insert.setString(1, zone.id());
                    insert.setString(2, data.saveToString());
                    insert.addBatch();
                }
                insert.executeBatch();
                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            }
        }
    }

    public Map<UUID, StatsRow> loadStats() throws SQLException {
        Map<UUID, StatsRow> stats = new LinkedHashMap<>();
        try (Connection connection = open();
                PreparedStatement statement =
                        connection.prepareStatement(
                                "SELECT uuid, kills, deaths, assists, streak, max_streak, pvp_millis FROM `"
                                        + playersTable
                                        + "`");
                ResultSet results = statement.executeQuery()) {
            while (results.next()) {
                UUID uuid = UUID.fromString(results.getString("uuid"));
                stats.put(
                        uuid,
                        new StatsRow(
                                results.getLong("kills"),
                                results.getLong("deaths"),
                                results.getLong("assists"),
                                results.getLong("streak"),
                                results.getLong("max_streak"),
                                results.getLong("pvp_millis")));
            }
        }
        return stats;
    }

    public void saveStats(Map<UUID, StatsService.Stats> stats) throws SQLException {
        try (Connection connection = open();
                PreparedStatement statement =
                        connection.prepareStatement(
                                "INSERT INTO `"
                                        + playersTable
                                        + "` (uuid, kills, deaths, assists, streak, max_streak, pvp_millis) VALUES (?, ?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE kills=VALUES(kills), deaths=VALUES(deaths), assists=VALUES(assists), streak=VALUES(streak), max_streak=VALUES(max_streak), pvp_millis=VALUES(pvp_millis)")) {
            for (Map.Entry<UUID, StatsService.Stats> entry : stats.entrySet()) {
                StatsService.Stats statsEntry = entry.getValue();
                statement.setString(1, entry.getKey().toString());
                statement.setLong(2, statsEntry.kills);
                statement.setLong(3, statsEntry.deaths);
                statement.setLong(4, statsEntry.assists);
                statement.setLong(5, statsEntry.streak);
                statement.setLong(6, statsEntry.maxStreak);
                statement.setLong(7, statsEntry.pvpMillis);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    public record StatsRow(
            long kills, long deaths, long assists, long streak, long maxStreak, long pvpMillis) {}

    private void connect() {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            try (Connection connection = open();
                    Statement statement = connection.createStatement()) {
                statement.executeUpdate(
                        "CREATE TABLE IF NOT EXISTS `"
                                + zonesTable
                                + "` (id VARCHAR(64) NOT NULL PRIMARY KEY, data LONGTEXT NOT NULL)");
                statement.executeUpdate(
                        "CREATE TABLE IF NOT EXISTS `"
                                + playersTable
                                + "` (uuid VARCHAR(36) NOT NULL PRIMARY KEY, kills BIGINT NOT NULL DEFAULT 0, deaths BIGINT NOT NULL DEFAULT 0, assists BIGINT NOT NULL DEFAULT 0, streak BIGINT NOT NULL DEFAULT 0, max_streak BIGINT NOT NULL DEFAULT 0, pvp_millis BIGINT NOT NULL DEFAULT 0)");
                try {
                    statement.executeUpdate(
                            "ALTER TABLE `"
                                    + playersTable
                                    + "` ADD COLUMN assists BIGINT NOT NULL DEFAULT 0");
                } catch (SQLException ignored) {
                }
            }
            plugin.getLogger()
                    .info(
                            "Connected to MySQL storage using tables "
                                    + zonesTable
                                    + " and "
                                    + playersTable
                                    + ".");
        } catch (Exception exception) {
            mysql = false;
            plugin.getLogger()
                    .warning(
                            "MySQL is unavailable. Falling back to YAML: "
                                    + exception.getMessage());
        }
    }

    private Connection open() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, username, password);
    }

    private String value(ConfigurationSection section, String path, String fallback) {
        return section == null ? fallback : section.getString(path, fallback);
    }

    private String tablePart(String input) {
        String safe = input.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_]", "");
        if (safe.isBlank())
            throw new IllegalArgumentException(
                    "MySQL table names may use only letters, numbers, and _");
        return safe;
    }
}
