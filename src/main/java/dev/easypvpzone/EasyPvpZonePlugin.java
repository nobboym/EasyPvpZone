package dev.easypvpzone;

import dev.easypvpzone.api.EasyPvpZoneAPI;
import dev.easypvpzone.command.EpzCommand;
import dev.easypvpzone.listener.PvpListener;
import dev.easypvpzone.placeholder.EasyPvpZoneExpansion;
import dev.easypvpzone.service.ConfigService;
import dev.easypvpzone.service.HologramService;
import dev.easypvpzone.service.KitRotationService;
import dev.easypvpzone.service.KitService;
import dev.easypvpzone.service.PlayerService;
import dev.easypvpzone.service.PvpRules;
import dev.easypvpzone.service.SelectionService;
import dev.easypvpzone.service.StatsService;
import dev.easypvpzone.service.StorageService;
import dev.easypvpzone.service.ZoneActionService;
import dev.easypvpzone.service.ZoneService;
import dev.easypvpzone.util.MessageFormatter;

import net.kyori.adventure.text.Component;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class EasyPvpZonePlugin extends JavaPlugin {
    private ZoneService zones;
    private SelectionService selections;
    private KitService kits;
    private PlayerService players;
    private StatsService stats;
    private PvpRules rules;
    private KitRotationService kitRotation;
    private HologramService holograms;
    private StorageService storage;
    private ZoneActionService actions;
    private ConfigService configs;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        configs = new ConfigService(this);
        storage = new StorageService(this);
        zones = new ZoneService(this);
        selections = new SelectionService(this);
        kits = new KitService(this);
        players = new PlayerService(this);
        stats = new StatsService(this);
        rules = new PvpRules(this);
        actions = new ZoneActionService(this);
        kitRotation = new KitRotationService(this);
        holograms = new HologramService(this);
        EasyPvpZoneAPI.initialize(this);

        EpzCommand command = new EpzCommand(this);
        PluginCommand epz = getCommand("epz");
        if (epz == null) throw new IllegalStateException("epz command is missing from plugin.yml");
        epz.setExecutor(command);
        epz.setTabCompleter(command);
        getServer().getPluginManager().registerEvents(new PvpListener(this), this);
        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new EasyPvpZoneExpansion(this).register();
        }
    }

    @Override
    public void onDisable() {
        kitRotation.stop();
        holograms.shutdown();
        players.restoreAll();
        selections.restoreAll();
        zones.save();
        kits.save();
        stats.save();
    }

    public ZoneService zones() {
        return zones;
    }

    public SelectionService selections() {
        return selections;
    }

    public KitService kits() {
        return kits;
    }

    public PlayerService players() {
        return players;
    }

    public StatsService stats() {
        return stats;
    }

    public PvpRules rules() {
        return rules;
    }

    public KitRotationService kitRotation() {
        return kitRotation;
    }

    public HologramService holograms() {
        return holograms;
    }

    public StorageService storage() {
        return storage;
    }

    public ZoneActionService actions() {
        return actions;
    }

    public ConfigService configs() {
        return configs;
    }

    /** Rebuilds optional database storage after /epz reload changes its settings. */
    public void reloadStorage() {
        storage = new StorageService(this);
    }

    public Component format(String message) {
        return MessageFormatter.parse(message);
    }
}
