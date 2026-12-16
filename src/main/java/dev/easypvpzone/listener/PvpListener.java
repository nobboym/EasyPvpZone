package dev.easypvpzone.listener;

import dev.easypvpzone.EasyPvpZonePlugin;
import dev.easypvpzone.event.PlayerKillInZoneEvent;
import dev.easypvpzone.event.PlayerLeavePvpZoneEvent;
import dev.easypvpzone.event.PlayerStreakChangeEvent;
import dev.easypvpzone.model.Zone;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class PvpListener implements Listener {
    private final EasyPvpZonePlugin plugin;
    private final Map<org.bukkit.Location, TemporaryBlock> temporaryBlocks = new HashMap<>();
    private final Map<UUID, Map<UUID, Long>> damageContributors = new HashMap<>();

    public PvpListener(EasyPvpZonePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onSelect(PlayerInteractEvent event) {
        if (event.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) return;
        Player player = event.getPlayer();
        if (!plugin.selections().isSelecting(player)
                || player.getInventory().getItemInMainHand().getType() != selectorMaterial())
            return;
        if (event.getAction() == Action.LEFT_CLICK_AIR
                || event.getAction() == Action.LEFT_CLICK_BLOCK) {
            event.setCancelled(true);
            player.sendRichMessage(plugin.selections().undo(player));
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null)
            return;
        event.setCancelled(true);
        String result = plugin.selections().select(player, event.getClickedBlock());
        if (result != null) player.sendRichMessage(result);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTemporaryBlockToolUse(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.getClickedBlock() == null
                || !plugin.players().isActive(event.getPlayer())) return;
        if (!event.getPlayer().getInventory().getItemInMainHand().getType().name().endsWith("_AXE"))
            return;
        org.bukkit.Location location = event.getClickedBlock().getLocation();
        TemporaryBlock tracked = temporaryBlocks.get(location);
        if (tracked == null) return;
        // Minecraft strips the log after this event. Refresh only its displayed block data, not the
        // refund item or timer.
        plugin.getServer()
                .getScheduler()
                .runTask(
                        plugin,
                        () ->
                                temporaryBlocks.computeIfPresent(
                                        location,
                                        (ignored, current) ->
                                                current.placementId.equals(tracked.placementId)
                                                        ? current.withBlockData(
                                                                location.getBlock()
                                                                        .getBlockData()
                                                                        .getAsString())
                                                        : current));
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreakWhileSelecting(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (plugin.selections().isSelecting(player)
                && player.getInventory().getItemInMainHand().getType() == selectorMaterial())
            event.setCancelled(true);
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (event.getTo() == null || sameBlock(event.getFrom(), event.getTo())) return;
        plugin.players().updateLocation(event.getPlayer(), event.getTo());
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        plugin.getServer()
                .getScheduler()
                .runTask(
                        plugin,
                        () -> plugin.players().updateLocation(event.getPlayer(), event.getTo()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockedCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (!plugin.players().isActive(player)) return;
        String command =
                event.getMessage().substring(1).split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        if (!plugin.rules().blocksCommand(command)) return;
        event.setCancelled(true);
        player.sendMessage(plugin.format(plugin.rules().blockedCommandMessage()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        Player attacker = playerSource(event.getDamager());
        if (attacker == null) return;
        if (hasBypass(attacker)) return;
        Optional<Zone> attackerZone = plugin.zones().find(attacker.getLocation());
        Optional<Zone> victimZone = plugin.zones().find(victim.getLocation());
        if (attackerZone.isPresent()
                && victimZone.isPresent()
                && attackerZone.get().id().equals(victimZone.get().id())) {
            event.setCancelled(!plugin.rules().allowPlayerPvp(true));
            if (plugin.rules().allowPlayerPvp(true))
                damageContributors
                        .computeIfAbsent(victim.getUniqueId(), ignored -> new HashMap<>())
                        .put(attacker.getUniqueId(), System.currentTimeMillis());
        } else if (attackerZone.isEmpty() && victimZone.isEmpty()) {
            event.setCancelled(!plugin.rules().allowPlayerPvp(false));
        } else event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onProtectedDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (hasBypass(player)) return;
        boolean inside = plugin.zones().find(player.getLocation()).isPresent();
        boolean allowed =
                switch (event.getCause()) {
                    case FALL -> plugin.rules().allowFall(inside);
                    case VOID -> plugin.rules().allowVoid(inside);
                    case DROWNING -> plugin.rules().allowDrowning(inside);
                    case FIRE, FIRE_TICK, LAVA, HOT_FLOOR, CAMPFIRE ->
                            plugin.rules().allowFire(inside);
                    default -> true;
                };
        if (!allowed) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFoodLevelChange(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player
                && !hasBypass(player)
                && !plugin.rules()
                        .allowHunger(plugin.zones().find(player.getLocation()).isPresent()))
            event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlaceBlock(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (hasBypass(player)) return;
        boolean inside = plugin.zones().find(player.getLocation()).isPresent();
        if (!plugin.rules().allowBlockPlace(inside)) {
            event.setCancelled(true);
            return;
        }
        if (!plugin.players().isActive(player)) return;
        Block block = event.getBlockPlaced();
        org.bukkit.Location location = block.getLocation();
        String placedData = block.getBlockData().getAsString();
        TemporaryBlock temporaryBlock =
                new TemporaryBlock(
                        UUID.randomUUID(),
                        placedData,
                        player.getUniqueId(),
                        oneItem(event.getItemInHand()));
        temporaryBlocks.put(location, temporaryBlock);
        plugin.getServer()
                .getScheduler()
                .runTaskLater(
                        plugin,
                        () -> removeTemporaryBlock(location, temporaryBlock.placementId),
                        plugin.rules().placedBlockLifetimeTicks());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreakTemporaryBlock(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (hasBypass(player)) return;
        boolean inside = plugin.zones().find(player.getLocation()).isPresent();
        TemporaryBlock temporaryBlock = temporaryBlocks.get(event.getBlock().getLocation());
        if (inside && temporaryBlock == null) {
            event.setCancelled(true);
            return;
        }
        if (!isSelectionToolUse(player) && !plugin.rules().allowBlockBreak(inside)) {
            event.setCancelled(true);
            return;
        }
        temporaryBlock = temporaryBlocks.remove(event.getBlock().getLocation());
        if (temporaryBlock != null) {
            event.setDropItems(false);
            event.setExpToDrop(0);
            refundTemporaryBlock(temporaryBlock);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (!hasBypass(event.getPlayer())
                && !plugin.rules()
                        .allowItemDrop(
                                plugin.zones().find(event.getPlayer().getLocation()).isPresent()))
            event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onItemPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (hasBypass(player)) return;
        if (!plugin.rules()
                .allowItemPickup(plugin.zones().find(player.getLocation()).isPresent())) {
            event.setCancelled(true);
            return;
        }
        if (!plugin.players().isActive(player)) return;
        Material material = event.getItem().getItemStack().getType();
        if (material == Material.ARROW
                || material == Material.SPECTRAL_ARROW
                || material == Material.TIPPED_ARROW) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockInteract(PlayerInteractEvent event) {
        if (event.getClickedBlock() == null || isSelectionToolUse(event.getPlayer())) return;
        if (hasBypass(event.getPlayer())) return;
        boolean inside = plugin.zones().find(event.getPlayer().getLocation()).isPresent();
        if (event.getItem() != null
                && event.getItem().getType().isBlock()
                && plugin.rules().allowBlockPlace(inside)) return;
        if (!plugin.rules().allowBlockInteract(inside)) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onShootBow(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player player)
                || !(event.getProjectile() instanceof AbstractArrow arrow)
                || !plugin.players().isActive(player)) return;
        arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        if (!plugin.rules().arrowRefill()) return;
        if (plugin.rules().makeBowsInfinite()) removeOneArrow(player);
        plugin.players().setArrowCooldown(player, plugin.rules().arrowRefillTicks());
        showArrowCountdown(player, plugin.rules().arrowRefillTicks());
        plugin.getServer()
                .getScheduler()
                .runTaskLater(
                        plugin,
                        () -> {
                            if (plugin.players().isActive(player))
                                giveHotbarItem(player, new ItemStack(Material.ARROW));
                        },
                        plugin.rules().arrowRefillTicks());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Optional<Zone> zone = plugin.players().zone(victim);
        if (zone.isEmpty()) return;
        event.getDrops().clear();
        event.setDroppedExp(0);
        Player killer = victim.getKiller();
        long oldVictimStreak = plugin.stats().get(victim.getUniqueId()).streak;
        plugin.stats().death(victim);
        plugin.getServer()
                .getPluginManager()
                .callEvent(new PlayerStreakChangeEvent(victim, oldVictimStreak, 0));
        if (killer != null
                && plugin.players()
                        .zone(killer)
                        .filter(current -> current.id().equals(zone.get().id()))
                        .isPresent()) {
            long oldKillerStreak = plugin.stats().get(killer.getUniqueId()).streak;
            plugin.stats().kill(killer);
            plugin.getServer()
                    .getPluginManager()
                    .callEvent(
                            new PlayerStreakChangeEvent(
                                    killer, oldKillerStreak, oldKillerStreak + 1));
            plugin.getServer()
                    .getPluginManager()
                    .callEvent(new PlayerKillInZoneEvent(killer, victim, zone.get()));
            rewardKill(killer);
            String weapon =
                    killer.getInventory()
                            .getItemInMainHand()
                            .getType()
                            .name()
                            .toLowerCase(Locale.ROOT)
                            .replace('_', ' ');
            String message =
                    replaceKillPlaceholders(
                            randomKillMessage(), killer, victim, weapon, oldKillerStreak + 1);
            event.deathMessage(null);
            plugin.getServer().broadcast(plugin.format(message));
            playKillEffects(victim);
        }
        rewardAssists(victim, killer, zone.get());
        clearTemporaryBlocks(victim.getUniqueId());
        plugin.actions().run("death", victim, zone.get());
        plugin.players().markDeath(victim);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTotemPop(EntityResurrectEvent event) {
        if (!(event.getEntity() instanceof Player player)
                || plugin.players().zone(player).isEmpty()) return;
        var config = plugin.configs().pvp();
        if (!config.getBoolean("pvp.effects.totem.enabled", true)) return;

        org.bukkit.Location center = player.getLocation().add(0, 1, 0).clone();
        Particle particle =
                configuredParticle("pvp.effects.totem.particle", Particle.TOTEM_OF_UNDYING);
        int duration = Math.clamp(config.getInt("pvp.effects.totem.duration-ticks", 12), 1, 60);
        int perTick = Math.clamp(config.getInt("pvp.effects.totem.particles-per-tick", 18), 1, 100);
        new BukkitRunnable() {
            private int tick;

            @Override
            public void run() {
                if (!player.isOnline()
                        || !center.getWorld().equals(player.getWorld())
                        || tick >= duration) {
                    cancel();
                    return;
                }
                tick++;
                double radius = 0.25 + (tick / (double) duration) * 0.9;
                for (int i = 0; i < perTick; i++) {
                    double angle = (Math.PI * 2 * i / perTick) + tick * 0.22;
                    double y = Math.sin(angle * 2 + tick * 0.3) * 0.25;
                    center.getWorld()
                            .spawnParticle(
                                    particle,
                                    center.getX() + Math.cos(angle) * radius,
                                    center.getY() + y,
                                    center.getZ() + Math.sin(angle) * radius,
                                    1,
                                    0,
                                    0,
                                    0,
                                    0);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        plugin.getServer()
                .getScheduler()
                .runTask(plugin, () -> plugin.players().restoreAfterRespawn(event.getPlayer()));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.getServer()
                .getScheduler()
                .runTask(
                        plugin,
                        () -> {
                            plugin.players().restoreAfterRespawn(event.getPlayer());
                            plugin.players().updateLocation(event.getPlayer());
                        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.selections().cancel(event.getPlayer());
        clearTemporaryBlocks(event.getPlayer().getUniqueId());
        damageContributors.remove(event.getPlayer().getUniqueId());
        damageContributors
                .values()
                .forEach(contributors -> contributors.remove(event.getPlayer().getUniqueId()));
        plugin.players().leave(event.getPlayer());
    }

    @EventHandler
    public void onKick(PlayerKickEvent event) {
        clearTemporaryBlocks(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onLeavePvp(PlayerLeavePvpZoneEvent event) {
        clearTemporaryBlocks(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        plugin.kits().closeEditor(event.getInventory());
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (plugin.kits().isEditor(event.getView().getTopInventory())) {
            plugin.kits().handleEditorClick(event);
            return;
        }
        if (event.getWhoClicked() instanceof Player player
                && plugin.players().isActive(player)
                && !hasBypass(player)
                && (!plugin.rules().allowInventoryClick()
                        || event.getClick().isKeyboardClick()
                                && !plugin.rules().allowHotbarNumberSwap()))
            event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (plugin.kits().isEditor(event.getView().getTopInventory())) {
            plugin.kits().handleEditorDrag(event);
            return;
        }
        if (event.getWhoClicked() instanceof Player player
                && plugin.players().isActive(player)
                && !hasBypass(player)
                && !plugin.rules().allowInventoryDrag()) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        if (!hasBypass(event.getPlayer())
                && !plugin.rules()
                        .allowOffhand(
                                plugin.zones().find(event.getPlayer().getLocation()).isPresent()))
            event.setCancelled(true);
    }

    private void removeTemporaryBlock(org.bukkit.Location location, UUID placementId) {
        TemporaryBlock expected = temporaryBlocks.get(location);
        if (expected == null || !expected.placementId.equals(placementId)) return;
        temporaryBlocks.remove(location);
        Block block = location.getBlock();
        if (expected.blockData.equals(block.getBlockData().getAsString())) {
            block.setType(Material.AIR, false);
            refundTemporaryBlock(expected);
        }
    }

    private void clearTemporaryBlocks(UUID owner) {
        temporaryBlocks
                .entrySet()
                .removeIf(entry -> {
                    TemporaryBlock block = entry.getValue();
                    if (!block.owner.equals(owner)) return false;
                    org.bukkit.Location location = entry.getKey();
                    if (block.blockData.equals(location.getBlock().getBlockData().getAsString()))
                        location.getBlock().setType(Material.AIR, false);
                    return true;
                });
    }

    private void refundTemporaryBlock(TemporaryBlock temporaryBlock) {
        if (!plugin.rules().refundPlacedBlocks()) return;
        Player owner = plugin.getServer().getPlayer(temporaryBlock.owner);
        if (owner != null && plugin.players().isActive(owner))
            giveHotbarItem(owner, temporaryBlock.item);
    }

    private void removeOneArrow(Player player) {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack item = player.getInventory().getItem(slot);
            if (item == null || item.getType() != Material.ARROW) continue;
            if (item.getAmount() == 1) player.getInventory().setItem(slot, null);
            else item.setAmount(item.getAmount() - 1);
            return;
        }
    }

    private void showArrowCountdown(Player player, long delayTicks) {
        if (!plugin.rules().arrowActionBar()) return;
        long totalSeconds = Math.max(1, (long) Math.ceil(delayTicks / 20.0));
        for (long seconds = totalSeconds; seconds > 0; seconds--) {
            long waitTicks = (totalSeconds - seconds) * 20;
            long displayedSeconds = seconds;
            plugin.getServer()
                    .getScheduler()
                    .runTaskLater(
                            plugin,
                            () -> {
                                if (plugin.players().isActive(player))
                                    player.sendActionBar(
                                            plugin.format(
                                                    plugin.rules()
                                                            .arrowActionBarMessage()
                                                            .replace(
                                                                    "%seconds%",
                                                                    String.valueOf(
                                                                            displayedSeconds))));
                            },
                            waitTicks);
        }
    }

    private void giveHotbarItem(Player player, ItemStack item) {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack current = player.getInventory().getItem(slot);
            if (current != null
                    && current.isSimilar(item)
                    && current.getAmount() < current.getMaxStackSize()) {
                int added =
                        Math.min(item.getAmount(), current.getMaxStackSize() - current.getAmount());
                current.setAmount(current.getAmount() + added);
                item.setAmount(item.getAmount() - added);
                if (item.getAmount() == 0) return;
            }
        }
        for (int slot = 0; slot < 9 && item.getAmount() > 0; slot++) {
            if (player.getInventory().getItem(slot) == null) {
                player.getInventory().setItem(slot, item);
                return;
            }
        }
    }

    private ItemStack oneItem(ItemStack item) {
        ItemStack result = item.clone();
        result.setAmount(1);
        return result;
    }

    private void rewardKill(Player killer) {
        if (plugin.rules().rewardHeal())
            killer.setHealth(killer.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue());
        if (plugin.rules().rewardGoldenApple())
            killer.getInventory().addItem(new ItemStack(Material.GOLDEN_APPLE));
    }

    private void rewardAssists(Player victim, Player killer, Zone zone) {
        Map<UUID, Long> contributors = damageContributors.remove(victim.getUniqueId());
        if (contributors == null) return;
        long threshold = System.currentTimeMillis() - plugin.rules().assistWindowMillis();
        for (Map.Entry<UUID, Long> entry : contributors.entrySet()) {
            if (entry.getValue() < threshold
                    || killer != null && entry.getKey().equals(killer.getUniqueId())) continue;
            Player contributor = plugin.getServer().getPlayer(entry.getKey());
            if (contributor != null
                    && plugin.players()
                            .zone(contributor)
                            .filter(current -> current.id().equals(zone.id()))
                            .isPresent()) plugin.stats().assist(contributor);
        }
    }

    private String replaceKillPlaceholders(
            String message, Player killer, Player victim, String weapon, long streak) {
        return message.replace("%killer%", killer.getName())
                .replace("%victim%", victim.getName())
                .replace("%weapon%", weapon)
                .replace("%streak%", String.valueOf(streak))
                .replace("<killer>", killer.getName())
                .replace("<victim>", victim.getName())
                .replace("<weapon>", weapon)
                .replace("<streak>", String.valueOf(streak));
    }

    private String randomKillMessage() {
        java.util.List<String> messages =
                plugin.configs().messages().getStringList("kill-messages");
        if (messages.isEmpty()) return plugin.rules().killMessage();
        return messages.get(ThreadLocalRandom.current().nextInt(messages.size()));
    }

    private void playKillEffects(Player victim) {
        var config = plugin.configs().pvp();
        if (!config.getBoolean("pvp.effects.kill.enabled", true)) return;
        org.bukkit.Location location = victim.getLocation().add(0, 1, 0);
        Particle particle = configuredParticle("pvp.effects.kill.particle", Particle.FIREWORK);
        int count = Math.clamp(config.getInt("pvp.effects.kill.particle-count", 35), 0, 200);
        if (count > 0)
            location.getWorld().spawnParticle(particle, location, count, 0.45, 0.65, 0.45, 0.08);
        String soundName = config.getString("pvp.effects.kill.sound", "ENTITY_PLAYER_LEVELUP");
        if (soundName != null && !soundName.isBlank()) {
            try {
                location.getWorld()
                        .playSound(
                                location,
                                Sound.valueOf(soundName.toUpperCase(Locale.ROOT).replace('-', '_')),
                                0.8f,
                                1.25f);
            } catch (IllegalArgumentException ignored) {
                plugin.getLogger().warning("Unknown kill effect sound: " + soundName);
            }
        }
    }

    private Particle configuredParticle(String path, Particle fallback) {
        String name = plugin.configs().pvp().getString(path, fallback.name());
        try {
            return Particle.valueOf(name.toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException | NullPointerException ignored) {
            return fallback;
        }
    }

    private Player playerSource(Entity entity) {
        if (entity instanceof Player player) return player;
        if (entity instanceof Projectile projectile) {
            ProjectileSource source = projectile.getShooter();
            if (source instanceof Player player) return player;
        }
        return null;
    }

    private Material selectorMaterial() {
        Material material =
                Material.matchMaterial(
                        plugin.getConfig().getString("selection-item", "GOLDEN_HOE"));
        return material == null ? Material.GOLDEN_HOE : material;
    }

    private boolean hasBypass(Player player) {
        return player.hasPermission("easypvpzone.bypass");
    }

    private boolean isSelectionToolUse(Player player) {
        return plugin.selections().isSelecting(player)
                && player.getInventory().getItemInMainHand().getType() == selectorMaterial();
    }

    private boolean sameBlock(org.bukkit.Location first, org.bukkit.Location second) {
        return first.getBlockX() == second.getBlockX()
                && first.getBlockY() == second.getBlockY()
                && first.getBlockZ() == second.getBlockZ();
    }

    private record TemporaryBlock(UUID placementId, String blockData, UUID owner, ItemStack item) {
        private TemporaryBlock withBlockData(String newBlockData) {
            return new TemporaryBlock(placementId, newBlockData, owner, item);
        }
    }
}
