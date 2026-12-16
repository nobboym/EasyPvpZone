package dev.easypvpzone.service;

import dev.easypvpzone.EasyPvpZonePlugin;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;

/** Loads the smaller user-facing configuration files beside config.yml. */
public final class ConfigService {
    private final EasyPvpZonePlugin plugin;
    private FileConfiguration messages;
    private FileConfiguration pvp;
    private FileConfiguration actions;

    public ConfigService(EasyPvpZonePlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        messages = load("messages.yml");
        pvp = load("pvp.yml");
        actions = load("actions.yml");
    }

    public FileConfiguration messages() {
        return messages;
    }

    public FileConfiguration pvp() {
        return pvp;
    }

    public FileConfiguration actions() {
        return actions;
    }

    private FileConfiguration load(String name) {
        File file = new File(plugin.getDataFolder(), name);
        if (!file.exists()) plugin.saveResource(name, false);
        return YamlConfiguration.loadConfiguration(file);
    }
}
