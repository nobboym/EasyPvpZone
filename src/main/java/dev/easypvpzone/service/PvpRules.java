package dev.easypvpzone.service;

import dev.easypvpzone.EasyPvpZonePlugin;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Cached configuration used by the PvP event listeners. */
public final class PvpRules {
    private final EasyPvpZonePlugin plugin;
    private Set<String> blockedCommands = Set.of();
    private boolean outsideHunger,
            outsideFall,
            outsidePvp,
            outsideVoid,
            outsideFire,
            outsideDrowning,
            outsideOffhand;
    private boolean outsideDrop, outsidePickup, outsideBreak, outsidePlace, outsideInteract;
    private boolean insideHunger,
            insideFall,
            insidePvp,
            insideVoid,
            insideFire,
            insideDrowning,
            insideOffhand;
    private boolean insideDrop, insidePickup, insideBreak, insidePlace, insideInteract;
    private boolean insideInventoryClick, insideInventoryDrag, insideHotbarSwap;
    private boolean refundPlacedBlocks,
            arrowRefill,
            makeBowsInfinite,
            arrowActionBar,
            rewardHeal,
            rewardGoldenApple;
    private long placedBlockLifetimeTicks, arrowRefillTicks, assistWindowMillis;
    private String arrowActionBarMessage, blockedCommandMessage, killMessage;

    public PvpRules(EasyPvpZonePlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        FileConfiguration config = plugin.configs().pvp();
        blockedCommands =
                commandSet(
                        config.getStringList("pvp.blocked-commands"),
                        Set.of("gadgetsmenu", "reward", "fly"));
        outsideHunger = outside("disable_hunger_loss", true);
        outsideFall = outside("disable_fall_damage", true);
        outsidePvp = outside("disable_player_pvp", true);
        outsideVoid = outside("disable_void_death", true);
        outsideFire = outside("disable_fire_damage", true);
        outsideDrowning = outside("disable_drowning", true);
        outsideOffhand = outside("disable_off_hand_swap", false);
        outsideDrop = outside("disable_item_drop", true);
        outsidePickup = outside("disable_item_pickup", true);
        outsideBreak = outside("disable_block_break", true);
        outsidePlace = outside("disable_block_place", true);
        outsideInteract = outside("disable_block_interact", true);
        insideHunger = inside("enable_hunger_loss", true);
        insideFall = inside("enable_fall_damage", true);
        insidePvp = inside("enable_player_pvp", true);
        insideVoid = inside("enable_void_death", true);
        insideFire = inside("enable_fire_damage", true);
        insideDrowning = inside("enable_drowning", true);
        insideOffhand = inside("enable_off_hand_swap", true);
        insideDrop = inside("enable_item_drop", true);
        insidePickup = inside("enable_item_pickup", true);
        insideBreak = inside("enable_block_break", true);
        insidePlace = inside("enable_block_place", true);
        insideInteract = inside("enable_block_interact", true);
        insideInventoryClick = config.getBoolean("inside-zone.enable_inventory_click", true);
        insideInventoryDrag = config.getBoolean("inside-zone.enable_inventory_drag", true);
        insideHotbarSwap = config.getBoolean("inside-zone.enable_hotbar_number_swap", true);
        refundPlacedBlocks = config.getBoolean("pvp.block-placement.refund-on-remove", true);
        placedBlockLifetimeTicks =
                secondsToTicks(config.getDouble("pvp.block-placement.remove-after-seconds", 5));
        arrowRefill = config.getBoolean("pvp.arrow-refill.enabled", true);
        arrowRefillTicks = secondsToTicks(config.getDouble("pvp.arrow-refill.delay-seconds", 5));
        makeBowsInfinite = config.getBoolean("pvp.arrow-refill.make-bows-infinite", true);
        arrowActionBar = config.getBoolean("pvp.arrow-refill.action-bar.enabled", true);
        arrowActionBarMessage =
                config.getString(
                        "pvp.arrow-refill.action-bar.message", "&eNext arrow in &6%seconds%&es");
        rewardHeal = config.getBoolean("pvp.kill-rewards.heal-to-full", true);
        rewardGoldenApple = config.getBoolean("pvp.kill-rewards.give-golden-apple", true);
        assistWindowMillis =
                Math.max(0, Math.round(config.getDouble("pvp.assists.window-seconds", 15) * 1_000));
        blockedCommandMessage =
                plugin.configs()
                        .messages()
                        .getString(
                                "messages.blocked-command",
                                "&cYou cannot use that command while in a PvP zone.");
        killMessage =
                plugin.configs()
                        .messages()
                        .getString("kill-message", "&c%killer% &fdefeated &c%victim%");
    }

    public boolean blocksCommand(String command) {
        return blockedCommands.contains(command)
                || blockedCommands.stream().anyMatch(blocked -> command.endsWith(":" + blocked));
    }

    public boolean allowHunger(boolean inside) {
        return allowed(inside, insideHunger, outsideHunger);
    }

    public boolean allowFall(boolean inside) {
        return allowed(inside, insideFall, outsideFall);
    }

    public boolean allowPlayerPvp(boolean inside) {
        return allowed(inside, insidePvp, outsidePvp);
    }

    public boolean allowVoid(boolean inside) {
        return allowed(inside, insideVoid, outsideVoid);
    }

    public boolean allowFire(boolean inside) {
        return allowed(inside, insideFire, outsideFire);
    }

    public boolean allowDrowning(boolean inside) {
        return allowed(inside, insideDrowning, outsideDrowning);
    }

    public boolean allowOffhand(boolean inside) {
        return allowed(inside, insideOffhand, outsideOffhand);
    }

    public boolean allowItemDrop(boolean inside) {
        return allowed(inside, insideDrop, outsideDrop);
    }

    public boolean allowItemPickup(boolean inside) {
        return allowed(inside, insidePickup, outsidePickup);
    }

    public boolean allowBlockBreak(boolean inside) {
        return allowed(inside, insideBreak, outsideBreak);
    }

    public boolean allowBlockPlace(boolean inside) {
        return allowed(inside, insidePlace, outsidePlace);
    }

    public boolean allowBlockInteract(boolean inside) {
        return allowed(inside, insideInteract, outsideInteract);
    }

    public boolean allowInventoryClick() {
        return insideInventoryClick;
    }

    public boolean allowInventoryDrag() {
        return insideInventoryDrag;
    }

    public boolean allowHotbarNumberSwap() {
        return insideHotbarSwap;
    }

    public boolean refundPlacedBlocks() {
        return refundPlacedBlocks;
    }

    public long placedBlockLifetimeTicks() {
        return placedBlockLifetimeTicks;
    }

    public boolean arrowRefill() {
        return arrowRefill;
    }

    public long arrowRefillTicks() {
        return arrowRefillTicks;
    }

    public boolean makeBowsInfinite() {
        return makeBowsInfinite;
    }

    public boolean arrowActionBar() {
        return arrowActionBar;
    }

    public String arrowActionBarMessage() {
        return arrowActionBarMessage;
    }

    public boolean rewardHeal() {
        return rewardHeal;
    }

    public boolean rewardGoldenApple() {
        return rewardGoldenApple;
    }

    public long assistWindowMillis() {
        return assistWindowMillis;
    }

    public String blockedCommandMessage() {
        return blockedCommandMessage;
    }

    public String killMessage() {
        return killMessage;
    }

    private boolean outside(String key, boolean fallback) {
        return plugin.configs().pvp().getBoolean("outside-zone." + key, fallback);
    }

    private boolean inside(String key, boolean fallback) {
        return plugin.configs().pvp().getBoolean("inside-zone." + key, fallback);
    }

    private boolean allowed(boolean inside, boolean insideEnabled, boolean outsideDisabled) {
        return inside ? insideEnabled : !outsideDisabled;
    }

    private long secondsToTicks(double seconds) {
        return Math.max(0, Math.round(seconds * 20));
    }

    private Set<String> commandSet(java.util.List<String> values, Set<String> fallback) {
        Set<String> result = new HashSet<>();
        for (String value : values) {
            String command = value.toLowerCase(Locale.ROOT).trim();
            if (!command.isBlank())
                result.add(command.startsWith("/") ? command.substring(1) : command);
        }
        return result.isEmpty() ? fallback : Set.copyOf(result);
    }
}
