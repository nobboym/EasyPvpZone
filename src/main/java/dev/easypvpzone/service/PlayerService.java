package dev.easypvpzone.service;

import dev.easypvpzone.EasyPvpZonePlugin;
import dev.easypvpzone.event.PlayerEnterPvpZoneEvent;
import dev.easypvpzone.event.PlayerLeavePvpZoneEvent;
import dev.easypvpzone.model.Kit;
import dev.easypvpzone.model.PlayerSnapshot;
import dev.easypvpzone.model.Zone;

import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class PlayerService {
    private final EasyPvpZonePlugin plugin;
    private final Map<UUID, ActivePvp> active = new HashMap<>();
    private final Map<UUID, PlayerSnapshot> dead = new HashMap<>();
    private final Map<UUID, Long> arrowCooldowns = new HashMap<>();

    public PlayerService(EasyPvpZonePlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isActive(Player player) {
        return active.containsKey(player.getUniqueId());
    }

    public int activeCount() {
        return active.size();
    }

    public int activeZoneCount() {
        return (int) active.values().stream().map(state -> state.zone.id()).distinct().count();
    }

    public void setArrowCooldown(Player player, long delayTicks) {
        arrowCooldowns.put(player.getUniqueId(), System.currentTimeMillis() + delayTicks * 50L);
    }

    public long arrowCooldownSeconds(Player player) {
        Long until = arrowCooldowns.get(player.getUniqueId());
        if (until == null) return 0;
        long remaining = until - System.currentTimeMillis();
        if (remaining <= 0) {
            arrowCooldowns.remove(player.getUniqueId());
            return 0;
        }
        return (long) Math.ceil(remaining / 1000.0);
    }

    public Optional<Zone> zone(Player player) {
        ActivePvp state = active.get(player.getUniqueId());
        return state == null ? Optional.empty() : Optional.of(state.zone);
    }

    public Optional<String> currentKit(Player player) {
        ActivePvp state = active.get(player.getUniqueId());
        return state == null || state.kitName == null
                ? Optional.empty()
                : Optional.of(state.kitName);
    }

    public void updateLocation(Player player) {
        updateLocation(player, player.getLocation());
    }

    public void updateLocation(Player player, org.bukkit.Location location) {
        ActivePvp previous = active.get(player.getUniqueId());
        if (previous != null && previous.zone.contains(location)) return;
        Optional<Zone> now = plugin.zones().find(location);
        if (previous == null) now.ifPresent(zone -> enter(player, zone));
        else if (now.isEmpty() || !previous.zone.id().equals(now.get().id())) {
            leave(player);
            now.ifPresent(zone -> enter(player, zone));
        }
    }

    public void enter(Player player, Zone zone) {
        if (active.containsKey(player.getUniqueId())) return;
        PlayerSnapshot snapshot = PlayerSnapshot.take(player);
        Kit kit = zone.kitName() == null ? null : plugin.kits().get(zone.kitName());
        clearForPvp(player);
        if (kit != null) plugin.kits().apply(player, kit);
        active.put(
                player.getUniqueId(),
                new ActivePvp(
                        zone,
                        snapshot,
                        kit == null ? null : kit.name(),
                        System.currentTimeMillis()));
        plugin.getServer().getPluginManager().callEvent(new PlayerEnterPvpZoneEvent(player, zone));
        pluginMessage(player, "messages.entered", "zone", zone.id());
        plugin.actions().run("enter", player, zone);
    }

    public void leave(Player player) {
        ActivePvp state = active.remove(player.getUniqueId());
        if (state == null) return;
        arrowCooldowns.remove(player.getUniqueId());
        plugin.stats().addPvpTime(player, System.currentTimeMillis() - state.enteredAt);
        reset(player);
        state.snapshot.restore(player);
        plugin.getServer()
                .getPluginManager()
                .callEvent(new PlayerLeavePvpZoneEvent(player, state.zone));
        pluginMessage(player, "messages.left", "zone", state.zone.id());
        plugin.actions().run("leave", player, state.zone);
    }

    public void markDeath(Player player) {
        ActivePvp state = active.remove(player.getUniqueId());
        if (state == null) return;
        arrowCooldowns.remove(player.getUniqueId());
        plugin.stats().addPvpTime(player, System.currentTimeMillis() - state.enteredAt);
        dead.put(player.getUniqueId(), state.snapshot);
    }

    public void restoreAfterRespawn(Player player) {
        PlayerSnapshot snapshot = dead.remove(player.getUniqueId());
        if (snapshot != null) {
            reset(player);
            snapshot.restore(player);
        }
    }

    public void restoreAll() {
        active.keySet().stream()
                .toList()
                .forEach(uuid -> {
                    Player player = plugin.getServer().getPlayer(uuid);
                    if (player != null) leave(player);
                });
    }

    private void clearForPvp(Player player) {
        player.getInventory().clear();
        player.getInventory().setArmorContents(new org.bukkit.inventory.ItemStack[4]);
        player.getInventory().setItemInOffHand(null);
        player.getActivePotionEffects()
                .forEach(effect -> player.removePotionEffect(effect.getType()));
    }

    private void reset(Player player) {
        player.getInventory().clear();
        player.getInventory().setArmorContents(new org.bukkit.inventory.ItemStack[4]);
        player.getInventory().setItemInOffHand(null);
        player.getActivePotionEffects()
                .forEach(effect -> player.removePotionEffect(effect.getType()));
        player.setHealth(player.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue());
        player.setFoodLevel(20);
        player.setSaturation(20f);
    }

    private void pluginMessage(Player player, String path, String key, String value) {
        String message =
                plugin.configs()
                        .messages()
                        .getString(path, "")
                        .replace("<" + key + ">", value)
                        .replace("%" + key + "%", value);
        player.sendMessage(
                plugin.format(
                        plugin.configs().messages().getString("messages.prefix", "") + message));
    }

    private record ActivePvp(Zone zone, PlayerSnapshot snapshot, String kitName, long enteredAt) {}
}
