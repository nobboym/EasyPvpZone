package dev.easypvpzone.service;

import dev.easypvpzone.EasyPvpZonePlugin;
import dev.easypvpzone.model.Hologram;

import me.clip.placeholderapi.PlaceholderAPI;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Persistent TextDisplay holograms. One entity represents all lines to keep entity count low. */
public final class HologramService implements Listener {
    private final EasyPvpZonePlugin plugin;
    private final File file;
    private final Map<String, Hologram> holograms = new LinkedHashMap<>();
    private final Map<String, TextDisplay> displays = new LinkedHashMap<>();
    private final NamespacedKey hologramKey;
    private BukkitTask placeholderRefreshTask;

    public HologramService(EasyPvpZonePlugin plugin) {
        this.plugin = plugin;
        file = new File(plugin.getDataFolder(), "holograms.yml");
        hologramKey = new NamespacedKey(plugin, "hologram-id");
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        load();
    }

    public Collection<Hologram> all() {
        return List.copyOf(holograms.values());
    }

    public Hologram get(String id) {
        return holograms.get(id.toLowerCase(Locale.ROOT));
    }

    public boolean create(String id, Location location) {
        String key = id.toLowerCase(Locale.ROOT);
        if (holograms.containsKey(key)) return false;
        Hologram hologram =
                new Hologram(
                        id,
                        location.getWorld().getName(),
                        location.getX(),
                        location.getY(),
                        location.getZ(),
                        location.getYaw(),
                        location.getPitch(),
                        defaultBillboard(),
                        List.of("&fNew hologram"));
        holograms.put(key, hologram);
        render(hologram);
        save();
        return true;
    }

    public boolean remove(String id) {
        Hologram hologram = holograms.remove(id.toLowerCase(Locale.ROOT));
        if (hologram == null) return false;
        removeDisplay(hologram.id());
        save();
        return true;
    }

    public boolean move(String id, Location location) {
        Hologram hologram = get(id);
        if (hologram == null) return false;
        update(hologram.withLocation(location));
        return true;
    }

    public boolean setYaw(String id, float yaw) {
        Hologram hologram = get(id);
        if (hologram == null) return false;
        update(hologram.withYaw(yaw));
        return true;
    }

    public boolean setLine(String id, int line, String text) {
        Hologram hologram = get(id);
        if (hologram == null || line < 1 || line > hologram.lines().size()) return false;
        List<String> lines = new ArrayList<>(hologram.lines());
        lines.set(line - 1, text);
        update(hologram.withLines(lines));
        return true;
    }

    public boolean addLine(String id, String text) {
        Hologram hologram = get(id);
        if (hologram == null) return false;
        List<String> lines = new ArrayList<>(hologram.lines());
        lines.add(text);
        update(hologram.withLines(lines));
        return true;
    }

    public boolean removeLine(String id, int line) {
        Hologram hologram = get(id);
        if (hologram == null || line < 1 || line > hologram.lines().size()) return false;
        List<String> lines = new ArrayList<>(hologram.lines());
        lines.remove(line - 1);
        update(hologram.withLines(lines));
        return true;
    }

    public boolean setFacing(String id, String facing) {
        Hologram hologram = get(id);
        if (hologram == null) return false;
        try {
            update(
                    hologram.withBillboard(
                            Display.Billboard.valueOf(facing.toUpperCase(Locale.ROOT))));
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    public void load() {
        shutdown();
        removeManagedDisplays();
        holograms.clear();
        ConfigurationSection root =
                YamlConfiguration.loadConfiguration(file).getConfigurationSection("holograms");
        if (root == null) return;
        for (String id : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(id);
            if (section == null) continue;
            try {
                Display.Billboard billboard =
                        Display.Billboard.valueOf(
                                section.getString("billboard", "FIXED").toUpperCase(Locale.ROOT));
                Hologram hologram =
                        new Hologram(
                                id,
                                section.getString("world"),
                                section.getDouble("x"),
                                section.getDouble("y"),
                                section.getDouble("z"),
                                (float) section.getDouble("yaw"),
                                (float) section.getDouble("pitch"),
                                billboard,
                                section.getStringList("lines"));
                holograms.put(hologram.id().toLowerCase(Locale.ROOT), hologram);
                removeDuplicateDisplaysAt(hologram);
                render(hologram);
            } catch (RuntimeException ignored) {
            }
        }
        schedulePlaceholderRefresh();
    }

    public void save() {
        YamlConfiguration config = new YamlConfiguration();
        for (Hologram hologram : holograms.values()) {
            String path = "holograms." + hologram.id();
            config.set(path + ".world", hologram.worldName());
            config.set(path + ".x", hologram.x());
            config.set(path + ".y", hologram.y());
            config.set(path + ".z", hologram.z());
            config.set(path + ".yaw", hologram.yaw());
            config.set(path + ".pitch", hologram.pitch());
            config.set(path + ".billboard", hologram.billboard().name());
            config.set(path + ".lines", hologram.lines());
        }
        try {
            config.save(file);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not save holograms.yml", exception);
        }
    }

    public void shutdown() {
        if (placeholderRefreshTask != null) placeholderRefreshTask.cancel();
        placeholderRefreshTask = null;
        List.copyOf(displays.keySet()).forEach(this::removeDisplay);
        removeManagedDisplays();
    }

    private void update(Hologram hologram) {
        holograms.put(hologram.id(), hologram);
        render(hologram);
        save();
    }

    private void render(Hologram hologram) {
        removeDisplay(hologram.id());
        World world = Bukkit.getWorld(hologram.worldName());
        if (world == null) return;
        TextDisplay display =
                world.spawn(
                        hologram.location(world),
                        TextDisplay.class,
                        spawned -> configure(spawned, hologram));
        displays.put(hologram.id(), display);
    }

    private void configure(TextDisplay display, Hologram hologram) {
        display.text(plugin.format(resolvePlaceholders(String.join("\n", hologram.lines()))));
        display.getPersistentDataContainer()
                .set(hologramKey, PersistentDataType.STRING, hologram.id());
        // The YAML definition is the source of truth. Never save a runtime display into a world
        // chunk.
        display.setPersistent(false);
        display.setBillboard(hologram.billboard());
        display.setLineWidth(Math.max(1, plugin.getConfig().getInt("holograms.line-width", 200)));
        display.setTextOpacity(
                (byte)
                        Math.clamp(
                                plugin.getConfig().getInt("holograms.text-opacity", 255), 0, 255));
        display.setShadowed(plugin.getConfig().getBoolean("holograms.shadow", true));
        display.setSeeThrough(plugin.getConfig().getBoolean("holograms.see-through", false));
        applyBackground(display);
        float scale = (float) Math.max(0.01, plugin.getConfig().getDouble("holograms.scale", 1.0));
        display.setTransformation(
                new Transformation(
                        new Vector3f(),
                        new AxisAngle4f(),
                        new Vector3f(scale, scale, scale),
                        new AxisAngle4f()));
    }

    private void applyBackground(TextDisplay display) {
        String raw = plugin.getConfig().getString("holograms.background-color", "transparent");
        if (raw == null || raw.equalsIgnoreCase("transparent")) {
            display.setDefaultBackground(false);
            return;
        }
        try {
            String hex = raw.startsWith("#") ? raw.substring(1) : raw;
            display.setDefaultBackground(false);
            display.setBackgroundColor(Color.fromRGB(Integer.parseInt(hex, 16)));
        } catch (NumberFormatException exception) {
            display.setDefaultBackground(false);
        }
    }

    private Display.Billboard defaultBillboard() {
        try {
            return Display.Billboard.valueOf(
                    plugin.getConfig()
                            .getString("holograms.default-facing", "FIXED")
                            .toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return Display.Billboard.FIXED;
        }
    }

    private void removeDisplay(String id) {
        TextDisplay display = displays.remove(id);
        if (display != null && display.isValid()) display.remove();
    }

    private void removeManagedDisplays() {
        for (World world : Bukkit.getWorlds()) {
            for (TextDisplay display : world.getEntitiesByClass(TextDisplay.class)) {
                if (display.getPersistentDataContainer()
                        .has(hologramKey, PersistentDataType.STRING)) display.remove();
            }
        }
    }

    private void schedulePlaceholderRefresh() {
        if (plugin.getServer().getPluginManager().getPlugin("PlaceholderAPI") == null) return;
        double seconds = plugin.getConfig().getDouble("holograms.placeholder-refresh-seconds", 1.0);
        if (seconds <= 0) return;
        long ticks = Math.max(1, Math.round(seconds * 20));
        placeholderRefreshTask =
                plugin.getServer()
                        .getScheduler()
                        .runTaskTimer(
                                plugin,
                                () -> {
                                    for (Hologram hologram : holograms.values()) {
                                        TextDisplay display = displays.get(hologram.id());
                                        if (display != null && display.isValid())
                                            display.text(
                                                    plugin.format(
                                                            resolvePlaceholders(
                                                                    String.join(
                                                                            "\n",
                                                                            hologram.lines()))));
                                    }
                                },
                                ticks,
                                ticks);
    }

    private String resolvePlaceholders(String text) {
        if (plugin.getServer().getPluginManager().getPlugin("PlaceholderAPI") == null) return text;
        return PlaceholderAPI.setPlaceholders((org.bukkit.OfflinePlayer) null, text);
    }

    private void removeDuplicateDisplaysAt(Hologram hologram) {
        World world = Bukkit.getWorld(hologram.worldName());
        if (world == null) return;
        Location location = hologram.location(world);
        for (org.bukkit.entity.Entity entity : world.getNearbyEntities(location, 0.2, 0.2, 0.2)) {
            if (entity instanceof TextDisplay) entity.remove();
        }
    }

    /**
     * A chunk may load after the initial hologram pass (or restore entities saved
     * before holograms were made non-persistent). Keep only the runtime display
     * owned by this service when such an entity appears.
     */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (!(entity instanceof TextDisplay display)) continue;
            String id =
                    display.getPersistentDataContainer()
                            .get(hologramKey, PersistentDataType.STRING);
            if (id == null) continue;

            Hologram hologram = get(id);
            if (hologram == null) {
                display.remove();
                continue;
            }

            TextDisplay active = displays.get(hologram.id());
            if (active != null && active.isValid()) {
                if (active != display) display.remove();
                continue;
            }

            // The stored display was loaded from disk. Replace it with a fresh,
            // non-persistent display configured from holograms.yml.
            display.remove();
            if (display.getWorld().getName().equals(hologram.worldName())) render(hologram);
        }
    }
}
