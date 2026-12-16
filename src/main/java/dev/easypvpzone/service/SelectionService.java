package dev.easypvpzone.service;

import dev.easypvpzone.EasyPvpZonePlugin;
import dev.easypvpzone.model.Zone;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class SelectionService {
    public enum Mode {
        SQUARE,
        MANUAL
    }

    private final EasyPvpZonePlugin plugin;
    private final Map<UUID, Selection> selections = new HashMap<>();

    public SelectionService(EasyPvpZonePlugin plugin) {
        this.plugin = plugin;
    }

    public void begin(Player player, Mode mode) {
        cancel(player);
        selections.put(player.getUniqueId(), new Selection(mode));
    }

    public boolean isSelecting(Player player) {
        return selections.containsKey(player.getUniqueId());
    }

    public Mode mode(Player player) {
        Selection selection = selections.get(player.getUniqueId());
        return selection == null ? null : selection.mode;
    }

    public boolean setHeight(Player player, int minY, int maxY) {
        Selection selection = selections.get(player.getUniqueId());
        if (selection == null || minY > maxY) return false;
        selection.minY = minY;
        selection.maxY = maxY;
        return true;
    }

    public String undo(Player player) {
        Selection selection = selections.get(player.getUniqueId());
        if (selection == null || selection.points.isEmpty())
            return "<red>There are no selected points to undo.";
        Location lastPoint = selection.points.removeLast();
        BlockState original = selection.originals.remove(lastPoint);
        if (original != null) original.update(true, false);
        selection.finished = false;
        return "<yellow>Removed point "
                + (selection.points.size() + 1)
                + ". <green>"
                + selection.points.size()
                + " point(s) remain.";
    }

    public String select(Player player, Block block) {
        Selection selection = selections.get(player.getUniqueId());
        if (selection == null) return null;
        Location point = block.getLocation();
        if (selection.worldName != null && !selection.worldName.equals(point.getWorld().getName()))
            return "<red>All points must be in the same world.";
        selection.worldName = point.getWorld().getName();
        if (selection.mode == Mode.SQUARE && selection.points.size() == 2)
            return "<red>Use /epz createzone <id> or select a new mode.";
        if (selection.mode == Mode.MANUAL
                && selection.points.size() >= 3
                && sameBlock(selection.points.getFirst(), point)) {
            selection.finished = true;
            return "<green>Manual shape closed. Create it with /epz createzone <id>.";
        }
        selection.points.add(point);
        highlight(selection, block);
        if (selection.mode == Mode.SQUARE && selection.points.size() == 2)
            selection.finished = true;
        return "<green>Selected point <yellow>" + selection.points.size() + "</yellow>.";
    }

    public Zone finish(Player player, String id) {
        Selection selection = selections.get(player.getUniqueId());
        if (selection == null || !selection.finished) return null;
        List<Location> points = selection.points;
        List<Zone.Point> polygon;
        if (selection.mode == Mode.SQUARE) {
            Location a = points.get(0), b = points.get(1);
            polygon =
                    List.of(
                            new Zone.Point(a.getBlockX(), a.getBlockZ()),
                            new Zone.Point(b.getBlockX() + 1, a.getBlockZ()),
                            new Zone.Point(b.getBlockX() + 1, b.getBlockZ() + 1),
                            new Zone.Point(a.getBlockX(), b.getBlockZ() + 1));
            int minX = Math.min(a.getBlockX(), b.getBlockX()),
                    maxX = Math.max(a.getBlockX(), b.getBlockX());
            int minZ = Math.min(a.getBlockZ(), b.getBlockZ()),
                    maxZ = Math.max(a.getBlockZ(), b.getBlockZ());
            polygon =
                    List.of(
                            new Zone.Point(minX, minZ),
                            new Zone.Point(maxX + 1, minZ),
                            new Zone.Point(maxX + 1, maxZ + 1),
                            new Zone.Point(minX, maxZ + 1));
        } else {
            polygon =
                    points.stream()
                            .map(point -> new Zone.Point(point.getBlockX(), point.getBlockZ()))
                            .toList();
        }
        World world = points.getFirst().getWorld();
        int minY = selection.minY == null ? defaultMinY(world) : selection.minY;
        int maxY = selection.maxY == null ? defaultMaxY(world) : selection.maxY;
        Zone zone = new Zone(id, selection.worldName, minY, maxY, polygon);
        restore(selection);
        selections.remove(player.getUniqueId());
        return zone;
    }

    public void cancel(Player player) {
        Selection selection = selections.remove(player.getUniqueId());
        if (selection != null) restore(selection);
    }

    public void restoreAll() {
        selections.values().forEach(this::restore);
        selections.clear();
    }

    private void highlight(Selection selection, Block block) {
        selection.originals.putIfAbsent(block.getLocation(), block.getState());
        block.setType(Material.DIAMOND_BLOCK, false);
    }

    private void restore(Selection selection) {
        selection.originals.values().forEach(state -> state.update(true, false));
    }

    private boolean sameBlock(Location a, Location b) {
        return a.getBlockX() == b.getBlockX()
                && a.getBlockY() == b.getBlockY()
                && a.getBlockZ() == b.getBlockZ();
    }

    private int defaultMinY(World world) {
        return plugin.getConfig().getBoolean("selection-default-height.use-world-limits", true)
                ? world.getMinHeight()
                : plugin.getConfig().getInt("selection-default-height.min-y", -64);
    }

    private int defaultMaxY(World world) {
        return plugin.getConfig().getBoolean("selection-default-height.use-world-limits", true)
                ? world.getMaxHeight() - 1
                : plugin.getConfig().getInt("selection-default-height.max-y", 319);
    }

    private static final class Selection {
        private final Mode mode;
        private String worldName;
        private boolean finished;
        private Integer minY;
        private Integer maxY;
        private final List<Location> points = new ArrayList<>();
        private final Map<Location, BlockState> originals = new HashMap<>();

        private Selection(Mode mode) {
            this.mode = mode;
        }
    }
}
