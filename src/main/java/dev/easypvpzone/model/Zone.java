package dev.easypvpzone.model;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class Zone {
    private final String id;
    private final String worldName;
    private final int minY;
    private final int maxY;
    private final String kitName;
    private final List<String> kitRotation;
    private final Spawn spawn;
    private final boolean enabled;
    private final List<Point> polygon;

    public Zone(String id, String worldName, int minY, int maxY, List<Point> polygon) {
        this(id, worldName, minY, maxY, null, List.of(), null, true, polygon);
    }

    private Zone(
            String id,
            String worldName,
            int minY,
            int maxY,
            String kitName,
            List<String> kitRotation,
            Spawn spawn,
            boolean enabled,
            List<Point> polygon) {
        this.id = id.toLowerCase(Locale.ROOT);
        this.worldName = worldName;
        this.minY = Math.min(minY, maxY);
        this.maxY = Math.max(minY, maxY);
        this.kitName =
                kitName == null || kitName.isBlank() ? null : kitName.toLowerCase(Locale.ROOT);
        this.kitRotation =
                kitRotation.stream()
                        .filter(Objects::nonNull)
                        .map(name -> name.toLowerCase(Locale.ROOT))
                        .filter(name -> !name.isBlank() && !name.equals(this.kitName))
                        .distinct()
                        .toList();
        this.spawn = spawn;
        this.enabled = enabled;
        this.polygon = List.copyOf(removeCollinearPoints(polygon));
        if (this.polygon.size() < 3 || polygonArea(this.polygon) == 0)
            throw new IllegalArgumentException("A zone needs at least three non-collinear points");
    }

    public String id() {
        return id;
    }

    public String worldName() {
        return worldName;
    }

    public String kitName() {
        return kitName;
    }

    public Spawn spawn() {
        return spawn;
    }

    public boolean enabled() {
        return enabled;
    }

    public String nextKitName() {
        return kitRotation.isEmpty() ? kitName : kitRotation.getFirst();
    }

    public List<String> kitNames() {
        return kitName == null
                ? kitRotation
                : java.util.stream.Stream.concat(
                                java.util.stream.Stream.of(kitName), kitRotation.stream())
                        .toList();
    }

    public Zone withHeight(int minY, int maxY) {
        return new Zone(id, worldName, minY, maxY, kitName, kitRotation, spawn, enabled, polygon);
    }

    public Zone withKit(String kitName) {
        return new Zone(id, worldName, minY, maxY, kitName, List.of(), spawn, enabled, polygon);
    }

    public Zone withSpawn(Location location) {
        return new Zone(
                id,
                worldName,
                minY,
                maxY,
                kitName,
                kitRotation,
                new Spawn(
                        location.getX(),
                        location.getY(),
                        location.getZ(),
                        location.getYaw(),
                        location.getPitch()),
                enabled,
                polygon);
    }

    public Zone withEnabled(boolean enabled) {
        return new Zone(id, worldName, minY, maxY, kitName, kitRotation, spawn, enabled, polygon);
    }

    public Zone withAddedKit(String kitName) {
        if (this.kitName == null) return withKit(kitName);
        if (this.kitName.equalsIgnoreCase(kitName)
                || kitRotation.stream().anyMatch(current -> current.equalsIgnoreCase(kitName)))
            return this;
        java.util.ArrayList<String> kits = new java.util.ArrayList<>(kitRotation);
        kits.add(kitName);
        return new Zone(id, worldName, minY, maxY, this.kitName, kits, spawn, enabled, polygon);
    }

    public Zone withRemovedKit(String kitName) {
        if (this.kitName == null) return this;
        if (!this.kitName.equalsIgnoreCase(kitName))
            return new Zone(
                    id,
                    worldName,
                    minY,
                    maxY,
                    this.kitName,
                    kitRotation.stream()
                            .filter(current -> !current.equalsIgnoreCase(kitName))
                            .toList(),
                    spawn,
                    enabled,
                    polygon);
        if (kitRotation.isEmpty())
            return new Zone(id, worldName, minY, maxY, null, List.of(), spawn, enabled, polygon);
        return new Zone(
                id,
                worldName,
                minY,
                maxY,
                kitRotation.getFirst(),
                kitRotation.subList(1, kitRotation.size()),
                spawn,
                enabled,
                polygon);
    }

    public Zone rotateKit() {
        if (kitName == null || kitRotation.isEmpty()) return this;
        java.util.ArrayList<String> following =
                new java.util.ArrayList<>(kitRotation.subList(1, kitRotation.size()));
        following.add(kitName);
        return new Zone(
                id,
                worldName,
                minY,
                maxY,
                kitRotation.getFirst(),
                following,
                spawn,
                enabled,
                polygon);
    }

    public boolean contains(Location location) {
        if (!enabled
                || location.getWorld() == null
                || !worldName.equals(location.getWorld().getName())) return false;
        if (location.getY() < minY || location.getY() > maxY + 1) return false;
        double x = location.getX();
        double z = location.getZ();
        boolean inside = false;
        for (int i = 0, j = polygon.size() - 1; i < polygon.size(); j = i++) {
            Point a = polygon.get(i), b = polygon.get(j);
            if ((a.z > z) != (b.z > z) && x < (b.x - a.x) * (z - a.z) / (b.z - a.z) + a.x)
                inside = !inside;
        }
        return inside;
    }

    public void save(ConfigurationSection section) {
        section.set("world", worldName);
        section.set("min-y", minY);
        section.set("max-y", maxY);
        if (kitName != null) section.set("kit", kitName);
        section.set("enabled", enabled);
        if (!kitRotation.isEmpty()) section.set("kit-rotation", kitRotation);
        if (spawn != null) {
            section.set("spawn.x", spawn.x);
            section.set("spawn.y", spawn.y);
            section.set("spawn.z", spawn.z);
            section.set("spawn.yaw", spawn.yaw);
            section.set("spawn.pitch", spawn.pitch);
        }
        section.set(
                "points",
                polygon.stream()
                        .map(point -> point.x + "," + point.z)
                        .reduce((first, next) -> first + ";" + next)
                        .orElse(""));
    }

    public static Zone load(String id, ConfigurationSection section) {
        List<Point> polygon = loadPoints(section);
        Spawn spawn =
                section.contains("spawn.x")
                        ? new Spawn(
                                section.getDouble("spawn.x"),
                                section.getDouble("spawn.y"),
                                section.getDouble("spawn.z"),
                                (float) section.getDouble("spawn.yaw"),
                                (float) section.getDouble("spawn.pitch"))
                        : null;
        return new Zone(
                id,
                Objects.requireNonNull(section.getString("world")),
                section.getInt("min-y"),
                section.getInt("max-y"),
                section.getString("kit"),
                section.getStringList("kit-rotation"),
                spawn,
                section.getBoolean("enabled", true),
                polygon);
    }

    public record Point(int x, int z) {}

    public record Spawn(double x, double y, double z, float yaw, float pitch) {}

    private static List<Point> loadPoints(ConfigurationSection section) {
        String compact = section.getString("points");
        if (compact != null) {
            try {
                return java.util.Arrays.stream(compact.split(";", -1))
                        .filter(part -> !part.isBlank())
                        .map(part -> {
                            String[] values = part.split(",", -1);
                            if (values.length != 2)
                                throw new IllegalArgumentException("Invalid compact point");
                            return new Point(
                                    Integer.parseInt(values[0]), Integer.parseInt(values[1]));
                        })
                        .toList();
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException("Invalid compact zone points", exception);
            }
        }
        ConfigurationSection points = section.getConfigurationSection("points");
        if (points == null) throw new IllegalArgumentException("Zone has no points");
        // YAML section keys are strings: lexical sorting would put point 10 before point 2 after a
        // restart.
        return points.getKeys(false).stream()
                .sorted(Comparator.comparingInt(Integer::parseInt))
                .map(key -> new Point(points.getInt(key + ".x"), points.getInt(key + ".z")))
                .toList();
    }

    private static List<Point> removeCollinearPoints(List<Point> input) {
        List<Point> points = new ArrayList<>(input);
        boolean changed;
        do {
            changed = false;
            if (points.size() <= 3) break;
            for (int index = 0; index < points.size(); index++) {
                Point previous = points.get((index - 1 + points.size()) % points.size());
                Point current = points.get(index);
                Point next = points.get((index + 1) % points.size());
                long cross =
                        (long) (current.x - previous.x) * (next.z - current.z)
                                - (long) (current.z - previous.z) * (next.x - current.x);
                long between =
                        (long) (current.x - previous.x) * (current.x - next.x)
                                + (long) (current.z - previous.z) * (current.z - next.z);
                if (cross == 0 && between <= 0) {
                    points.remove(index);
                    changed = true;
                    break;
                }
            }
        } while (changed);
        return points;
    }

    private static long polygonArea(List<Point> points) {
        long area = 0;
        for (int index = 0; index < points.size(); index++) {
            Point current = points.get(index);
            Point next = points.get((index + 1) % points.size());
            area += (long) current.x * next.z - (long) current.z * next.x;
        }
        return area;
    }
}
