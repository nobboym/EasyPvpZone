package dev.easypvpzone.service;

import dev.easypvpzone.EasyPvpZonePlugin;
import dev.easypvpzone.model.Zone;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class ZoneService {
    private final EasyPvpZonePlugin plugin;
    private final File file;
    private final Map<String, Zone> zones = new LinkedHashMap<>();

    public ZoneService(EasyPvpZonePlugin plugin) {
        this.plugin = plugin;
        file = new File(plugin.getDataFolder(), "zones.yml");
        load();
    }

    public Optional<Zone> find(Location location) {
        return zones.values().stream().filter(zone -> zone.contains(location)).findFirst();
    }

    public Optional<Zone> get(String id) {
        return Optional.ofNullable(zones.get(id.toLowerCase()));
    }

    public Collection<Zone> all() {
        return zones.values();
    }

    public boolean containsId(String id) {
        return zones.containsKey(id.toLowerCase());
    }

    public void add(Zone zone) {
        zones.put(zone.id(), zone);
        save();
    }

    public boolean remove(String id) {
        boolean removed = zones.remove(id.toLowerCase()) != null;
        if (removed) save();
        return removed;
    }

    public boolean setHeight(String id, int minY, int maxY) {
        Zone zone = zones.get(id.toLowerCase());
        if (zone == null || minY > maxY) return false;
        zones.put(zone.id(), zone.withHeight(minY, maxY));
        save();
        return true;
    }

    public boolean setKit(String id, String kitName) {
        Zone zone = zones.get(id.toLowerCase());
        if (zone == null) return false;
        zones.put(zone.id(), zone.withKit(kitName));
        save();
        return true;
    }

    public boolean stop(String id) {
        Zone zone = zones.get(id.toLowerCase());
        if (zone == null || !zone.enabled()) return false;
        zones.put(zone.id(), zone.withEnabled(false));
        save();
        return true;
    }

    public boolean start(String id) {
        Zone zone = zones.get(id.toLowerCase());
        if (zone == null || zone.enabled()) return false;
        zones.put(zone.id(), zone.withEnabled(true));
        save();
        return true;
    }

    public boolean nextKit(String id) {
        Zone zone = zones.get(id.toLowerCase());
        if (zone == null || zone.rotateKit() == zone) return false;
        zones.put(zone.id(), zone.rotateKit());
        save();
        return true;
    }

    public boolean setSpawn(String id, Location location) {
        Zone zone = zones.get(id.toLowerCase());
        if (zone == null || !zone.worldName().equals(location.getWorld().getName())) return false;
        zones.put(zone.id(), zone.withSpawn(location));
        save();
        return true;
    }

    public boolean addKit(String id, String kitName) {
        Zone zone = zones.get(id.toLowerCase());
        if (zone == null) return false;
        zones.put(zone.id(), zone.withAddedKit(kitName));
        save();
        return true;
    }

    public boolean removeKit(String id, String kitName) {
        Zone zone = zones.get(id.toLowerCase());
        if (zone == null) return false;
        zones.put(zone.id(), zone.withRemovedKit(kitName));
        save();
        return true;
    }

    public int rotateKits() {
        int rotated = 0;
        for (Zone zone : List.copyOf(zones.values())) {
            Zone next = zone.rotateKit();
            if (next != zone) {
                zones.put(next.id(), next);
                rotated++;
            }
        }
        if (rotated > 0) save();
        return rotated;
    }

    public void load() {
        zones.clear();
        if (plugin.storage().isMySql()) {
            try {
                Map<String, Zone> databaseZones = plugin.storage().loadZones();
                if (!databaseZones.isEmpty()) {
                    zones.putAll(databaseZones);
                    return;
                }
            } catch (Exception exception) {
                plugin.getLogger()
                        .warning(
                                "Could not load zones from MySQL. Using YAML: "
                                        + exception.getMessage());
            }
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = config.getConfigurationSection("zones");
        if (root == null) return;
        boolean needsMigration = false;
        for (String id : root.getKeys(false)) {
            try {
                ConfigurationSection section = root.getConfigurationSection(id);
                if (section != null && section.isConfigurationSection("points"))
                    needsMigration = true;
                zones.put(id.toLowerCase(), Zone.load(id, section));
            } catch (RuntimeException ignored) {
            }
        }
        if (needsMigration || plugin.storage().isMySql() && !zones.isEmpty()) save();
    }

    public void save() {
        YamlConfiguration config = new YamlConfiguration();
        for (Zone zone : zones.values()) zone.save(config.createSection("zones." + zone.id()));
        try {
            config.save(file);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not save zones.yml", exception);
        }
        if (plugin.storage().isMySql()) {
            try {
                plugin.storage().saveZones(zones.values());
            } catch (Exception exception) {
                plugin.getLogger()
                        .warning(
                                "Could not save zones to MySQL. YAML backup was saved: "
                                        + exception.getMessage());
            }
        }
    }
}
