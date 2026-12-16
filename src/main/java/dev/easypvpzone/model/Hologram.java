package dev.easypvpzone.model;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;

import java.util.List;
import java.util.Locale;

public record Hologram(
        String id,
        String worldName,
        double x,
        double y,
        double z,
        float yaw,
        float pitch,
        Display.Billboard billboard,
        List<String> lines) {
    public Hologram {
        id = id.toLowerCase(Locale.ROOT);
        lines = List.copyOf(lines);
    }

    public Location location(World world) {
        return new Location(world, x, y, z, yaw, pitch);
    }

    public Hologram withLocation(Location location) {
        return new Hologram(
                id,
                location.getWorld().getName(),
                location.getX(),
                location.getY(),
                location.getZ(),
                location.getYaw(),
                location.getPitch(),
                billboard,
                lines);
    }

    public Hologram withYaw(float yaw) {
        return new Hologram(id, worldName, x, y, z, yaw, 0, Display.Billboard.FIXED, lines);
    }

    public Hologram withBillboard(Display.Billboard billboard) {
        return new Hologram(id, worldName, x, y, z, yaw, pitch, billboard, lines);
    }

    public Hologram withLines(List<String> lines) {
        return new Hologram(id, worldName, x, y, z, yaw, pitch, billboard, lines);
    }
}
