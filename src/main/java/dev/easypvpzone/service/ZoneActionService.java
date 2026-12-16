package dev.easypvpzone.service;

import dev.easypvpzone.EasyPvpZonePlugin;
import dev.easypvpzone.model.Zone;

import net.kyori.adventure.title.Title;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.Locale;

/** Executes administrator-configured actions when a player enters, leaves, or dies in a zone. */
public final class ZoneActionService {
    private final EasyPvpZonePlugin plugin;

    public ZoneActionService(EasyPvpZonePlugin plugin) {
        this.plugin = plugin;
    }

    public void run(String trigger, Player player, Zone zone) {
        for (String raw : plugin.configs().actions().getStringList("zone-actions." + trigger))
            execute(raw, player, zone);
    }

    private void execute(String raw, Player player, Zone zone) {
        if (raw == null || !raw.startsWith("[") || raw.indexOf(']') < 1) {
            warn("Invalid action: " + raw);
            return;
        }
        int closing = raw.indexOf(']');
        String type = raw.substring(1, closing).trim().toUpperCase(Locale.ROOT);
        String value = replace(raw.substring(closing + 1).trim(), player, zone);
        try {
            switch (type) {
                case "MESSAGE" -> player.sendMessage(plugin.format(value));
                case "BROADCAST" -> plugin.getServer().broadcast(plugin.format(value));
                case "ACTIONBAR" -> player.sendActionBar(plugin.format(value));
                case "TITLE" -> title(player, value);
                case "SOUND" ->
                        player.playSound(
                                player.getLocation(),
                                Sound.valueOf(
                                        value.toUpperCase(Locale.ROOT)
                                                .replace('.', '_')
                                                .replace('-', '_')),
                                1f,
                                1f);
                case "COMMAND" -> player.performCommand(withoutSlash(value));
                case "CONSOLE" ->
                        plugin.getServer()
                                .dispatchCommand(
                                        plugin.getServer().getConsoleSender(), withoutSlash(value));
                case "HEAL" ->
                        player.setHealth(
                                player.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue());
                case "HUNGER" -> {
                    player.setFoodLevel(20);
                    player.setSaturation(20f);
                }
                case "ITEM" -> item(player, value);
                default -> warn("Unknown zone action [" + type + "]");
            }
        } catch (IllegalArgumentException exception) {
            warn("Invalid [" + type + "] action: " + raw);
        }
    }

    private void title(Player player, String value) {
        String[] parts = value.split(";", -1);
        if (parts.length != 5) throw new IllegalArgumentException("Title needs five fields");
        Title.Times times =
                Title.Times.times(
                        Duration.ofMillis(parseTicks(parts[2])),
                        Duration.ofMillis(parseTicks(parts[3])),
                        Duration.ofMillis(parseTicks(parts[4])));
        player.showTitle(Title.title(plugin.format(parts[0]), plugin.format(parts[1]), times));
    }

    private void item(Player player, String value) {
        String[] parts = value.split("\\s+", 2);
        if (parts.length != 2) throw new IllegalArgumentException("Item needs material and amount");
        Material material = Material.matchMaterial(parts[0]);
        int amount = Integer.parseInt(parts[1]);
        if (material == null || amount < 1) throw new IllegalArgumentException("Invalid item");
        player.getInventory().addItem(new ItemStack(material, amount));
    }

    private long parseTicks(String input) {
        return Long.parseLong(input.trim()) * 50L;
    }

    private String replace(String value, Player player, Zone zone) {
        return value.replace("%player%", player.getName()).replace("%zone%", zone.id());
    }

    private String withoutSlash(String command) {
        return command.startsWith("/") ? command.substring(1) : command;
    }

    private void warn(String message) {
        plugin.getLogger().warning("Zone actions: " + message);
    }
}
