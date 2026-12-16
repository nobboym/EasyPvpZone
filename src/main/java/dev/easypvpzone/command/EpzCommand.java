package dev.easypvpzone.command;

import dev.easypvpzone.EasyPvpZonePlugin;
import dev.easypvpzone.model.Kit;
import dev.easypvpzone.model.Zone;
import dev.easypvpzone.service.SelectionService;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Locale;

public final class EpzCommand implements CommandExecutor, TabCompleter {
    private final EasyPvpZonePlugin plugin;

    public EpzCommand(EasyPvpZonePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) return help(sender);
        String action = args[0].toLowerCase(Locale.ROOT);
        if (sender instanceof Player player && plugin.zones().containsId(action))
            return teleportToArena(player, action);
        if (action.equals("status")) return status(sender, args);
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command must be run by a player.");
            return true;
        }
        if (!player.hasPermission("easypvpzone.admin")) {
            player.sendRichMessage("<red>You do not have permission.");
            return true;
        }
        return switch (action) {
            case "regionmode" -> regionMode(player, args);
            case "regionheight" -> regionHeight(player, args);
            case "zoneheight" -> zoneHeight(player, args);
            case "zonekit" -> zoneKit(player, args);
            case "zone" -> zone(player, args);
            case "setspawn" -> setSpawn(player, args);
            case "hologram" -> hologram(player, args);
            case "createzone" -> createZone(player, args);
            case "deletezone" -> deleteZone(player, args);
            case "list" -> list(player);
            case "kit" -> kit(player, args);
            case "reload" -> reload(player);
            default -> help(sender);
        };
    }

    private boolean teleportToArena(Player player, String id) {
        Zone zone = plugin.zones().get(id).orElse(null);
        if (zone == null || !zone.enabled()) {
            player.sendRichMessage("<red>This arena is currently stopped.");
            return true;
        }
        if (zone.spawn() == null) {
            player.sendRichMessage("<red>This arena does not have a spawn yet.");
            return true;
        }
        World world = plugin.getServer().getWorld(zone.worldName());
        if (world == null) {
            player.sendRichMessage("<red>The arena world is not loaded.");
            return true;
        }
        Zone.Spawn spawn = zone.spawn();
        player.teleport(
                new Location(world, spawn.x(), spawn.y(), spawn.z(), spawn.yaw(), spawn.pitch()));
        return true;
    }

    private boolean regionMode(Player player, String[] args) {
        if (args.length != 2) return usage(player, "/epz regionmode <square|manual>");
        try {
            SelectionService.Mode mode =
                    SelectionService.Mode.valueOf(args[1].toUpperCase(Locale.ROOT));
            plugin.selections().begin(player, mode);
            Material material =
                    Material.matchMaterial(
                            plugin.getConfig().getString("selection-item", "GOLDEN_HOE"));
            player.getInventory()
                    .addItem(new ItemStack(material == null ? Material.GOLDEN_HOE : material));
            player.sendRichMessage(
                    "<green>Right-click blocks with the selector to define your "
                            + mode.name().toLowerCase()
                            + " region.");
        } catch (IllegalArgumentException exception) {
            return usage(player, "/epz regionmode <square|manual>");
        }
        return true;
    }

    private boolean createZone(Player player, String[] args) {
        if (args.length != 2 && args.length != 4)
            return usage(player, "/epz createzone <id> [minY maxY]");
        if (!args[1].matches("[A-Za-z0-9_-]{1,32}")) {
            player.sendRichMessage("<red>Zone IDs may contain only letters, numbers, _ and -.");
            return true;
        }
        if (plugin.zones().containsId(args[1])) {
            player.sendRichMessage("<red>That zone already exists.");
            return true;
        }
        if (args.length == 4 && !setHeight(player, args[2], args[3])) return true;
        Zone zone = plugin.selections().finish(player, args[1]);
        if (zone == null) {
            player.sendRichMessage("<red>Complete a selection first.");
            return true;
        }
        plugin.zones().add(zone);
        player.sendRichMessage("<green>Created zone <yellow>" + zone.id() + "</yellow>.");
        return true;
    }

    private boolean regionHeight(Player player, String[] args) {
        if (args.length != 3) return usage(player, "/epz regionheight <minY> <maxY>");
        return setHeight(player, args[1], args[2]);
    }

    private boolean zoneHeight(Player player, String[] args) {
        if (args.length != 4) return usage(player, "/epz zoneheight <id> <minY> <maxY>");
        try {
            int minY = Integer.parseInt(args[2]), maxY = Integer.parseInt(args[3]);
            if (!plugin.zones().setHeight(args[1], minY, maxY)) {
                player.sendRichMessage("<red>Unknown zone, or minY is greater than maxY.");
                return true;
            }
            player.sendRichMessage(
                    "<green>Updated <yellow>"
                            + args[1]
                            + "</yellow> from Y "
                            + minY
                            + " to "
                            + maxY
                            + ".");
        } catch (NumberFormatException exception) {
            player.sendRichMessage("<red>Y values must be whole numbers.");
        }
        return true;
    }

    private boolean zoneKit(Player player, String[] args) {
        if (args.length == 3 && args[1].equalsIgnoreCase("list")) {
            Zone zone = plugin.zones().get(args[2]).orElse(null);
            if (zone == null) {
                player.sendRichMessage("<red>Unknown zone.");
                return true;
            }
            player.sendRichMessage(
                    "<gold>Zone kits:</gold> "
                            + (zone.kitNames().isEmpty()
                                    ? "none"
                                    : String.join(", ", zone.kitNames())));
            return true;
        }
        if (args.length == 4
                && (args[1].equalsIgnoreCase("add") || args[1].equalsIgnoreCase("remove"))) {
            String zoneId = args[2], kitName = args[3];
            if (plugin.kits().get(kitName) == null) {
                player.sendRichMessage("<red>Unknown kit.");
                return true;
            }
            boolean result =
                    args[1].equalsIgnoreCase("add")
                            ? plugin.zones().addKit(zoneId, kitName)
                            : plugin.zones().removeKit(zoneId, kitName);
            player.sendRichMessage(
                    result ? "<green>Zone kit rotation updated." : "<red>Unknown zone.");
            return true;
        }
        if (args.length != 3) return zoneKitHelp(player);
        String kitName = args[2].equalsIgnoreCase("none") ? null : args[2];
        if (kitName != null && plugin.kits().get(kitName) == null) {
            player.sendRichMessage("<red>Unknown kit.");
            return true;
        }
        player.sendRichMessage(
                plugin.zones().setKit(args[1], kitName)
                        ? "<green>Zone kit updated."
                        : "<red>Unknown zone.");
        return true;
    }

    private boolean setSpawn(Player player, String[] args) {
        if (args.length != 2) return usage(player, "/epz setspawn <arena>");
        Zone zone = plugin.zones().get(args[1]).orElse(null);
        if (zone == null) {
            player.sendRichMessage("<red>Unknown zone.");
            return true;
        }
        player.sendRichMessage(
                plugin.zones().setSpawn(zone.id(), player.getLocation())
                        ? "<green>Arena spawn saved with your current facing."
                        : "<red>Could not save the arena spawn.");
        return true;
    }

    private boolean zone(Player player, String[] args) {
        if (args.length != 3) return usage(player, "/epz zone <start|stop|nextkit> <arena>");
        if (args[1].equalsIgnoreCase("start")) {
            boolean started = plugin.zones().start(args[2]);
            if (started)
                plugin.getServer().getOnlinePlayers().forEach(plugin.players()::updateLocation);
            player.sendRichMessage(
                    started
                            ? "<green>Zone started."
                            : "<red>Unknown zone, or it is already running.");
            return true;
        }
        if (args[1].equalsIgnoreCase("stop")) {
            if (!plugin.zones().stop(args[2])) {
                player.sendRichMessage("<red>Unknown zone, or it is already stopped.");
                return true;
            }
            plugin.getServer().getOnlinePlayers().forEach(plugin.players()::updateLocation);
            player.sendRichMessage("<yellow>Zone stopped. Players were returned to normal mode.");
            return true;
        }
        if (args[1].equalsIgnoreCase("nextkit")) {
            player.sendRichMessage(
                    plugin.zones().nextKit(args[2])
                            ? "<green>Zone kit advanced to the next kit."
                            : "<red>Unknown zone or no next kit is configured.");
            return true;
        }
        return usage(player, "/epz zone <start|stop|nextkit> <arena>");
    }

    private boolean hologram(Player player, String[] args) {
        if (args.length < 2) return hologramHelp(player);
        String action = args[1].toLowerCase(Locale.ROOT);
        switch (action) {
            case "list" -> {
                String ids =
                        plugin.holograms().all().stream()
                                .map(hologram ->
                                        hologram.id() + " (" + hologram.lines().size() + " lines)")
                                .reduce((first, next) -> first + ", " + next)
                                .orElse("none");
                player.sendRichMessage("<gold>Holograms:</gold> " + ids);
            }
            case "create" -> {
                if (args.length != 3) return usage(player, "/epz hologram create <id>");
                if (!args[2].matches("[A-Za-z0-9_-]{1,32}")) {
                    player.sendRichMessage(
                            "<red>Hologram IDs may contain only letters, numbers, _ and -.");
                    return true;
                }
                player.sendRichMessage(
                        plugin.holograms().create(args[2], player.getLocation().add(0, 2, 0))
                                ? "<green>Hologram created above your head. Use setline to set its text."
                                : "<red>That hologram already exists.");
            }
            case "remove" -> {
                if (args.length != 3) return usage(player, "/epz hologram remove <id>");
                player.sendRichMessage(
                        plugin.holograms().remove(args[2])
                                ? "<green>Hologram removed."
                                : "<red>Unknown hologram.");
            }
            case "move" -> {
                if (args.length != 3 && args.length != 4 && args.length != 7)
                    return usage(player, "/epz hologram move <id> [yaw] or <id> <x> <y> <z> <yaw>");
                Location location = player.getLocation().add(0, 2, 0);
                try {
                    if (args.length == 4) location.setYaw(Float.parseFloat(args[3]));
                    if (args.length == 7)
                        location =
                                new Location(
                                        player.getWorld(),
                                        Double.parseDouble(args[3]),
                                        Double.parseDouble(args[4]),
                                        Double.parseDouble(args[5]),
                                        Float.parseFloat(args[6]),
                                        0);
                } catch (NumberFormatException exception) {
                    return usage(player, "/epz hologram move <id> [yaw] or <id> <x> <y> <z> <yaw>");
                }
                player.sendRichMessage(
                        plugin.holograms().move(args[2], location)
                                ? "<green>Hologram moved with horizontal facing "
                                        + location.getYaw()
                                        + " degrees."
                                : "<red>Unknown hologram.");
            }
            case "setline" -> {
                if (args.length < 5)
                    return usage(player, "/epz hologram setline <id> <line> <text>");
                player.sendRichMessage(
                        lineResult(
                                plugin.holograms()
                                        .setLine(args[2], lineNumber(args[3]), join(args, 4)),
                                "set"));
            }
            case "addline" -> {
                if (args.length < 4) return usage(player, "/epz hologram addline <id> <text>");
                player.sendRichMessage(
                        lineResult(plugin.holograms().addLine(args[2], join(args, 3)), "added"));
            }
            case "removeline" -> {
                if (args.length != 4) return usage(player, "/epz hologram removeline <id> <line>");
                player.sendRichMessage(
                        lineResult(
                                plugin.holograms().removeLine(args[2], lineNumber(args[3])),
                                "removed"));
            }
            case "facing" -> {
                if (args.length != 4)
                    return usage(player, "/epz hologram facing <id> <yaw-degrees>");
                try {
                    player.sendRichMessage(
                            plugin.holograms().setYaw(args[2], Float.parseFloat(args[3]))
                                    ? "<green>Hologram facing updated."
                                    : "<red>Unknown hologram.");
                } catch (NumberFormatException exception) {
                    return usage(player, "/epz hologram facing <id> <yaw-degrees>");
                }
            }
            default -> {
                return hologramHelp(player);
            }
        }
        return true;
    }

    private boolean setHeight(Player player, String min, String max) {
        try {
            int minY = Integer.parseInt(min), maxY = Integer.parseInt(max);
            if (!plugin.selections().setHeight(player, minY, maxY)) {
                player.sendRichMessage(
                        "<red>Start a region first, and make sure minY is not greater than maxY.");
                return false;
            }
            player.sendRichMessage(
                    "<green>Zone height set from <yellow>"
                            + minY
                            + "</yellow> to <yellow>"
                            + maxY
                            + "</yellow>.");
            return true;
        } catch (NumberFormatException exception) {
            player.sendRichMessage("<red>Y values must be whole numbers.");
            return false;
        }
    }

    private boolean deleteZone(Player player, String[] args) {
        if (args.length != 2) return usage(player, "/epz deletezone <id>");
        player.sendRichMessage(
                plugin.zones().remove(args[1]) ? "<green>Zone deleted." : "<red>Unknown zone.");
        return true;
    }

    private boolean list(Player player) {
        String names =
                plugin.zones().all().stream()
                        .map(Zone::id)
                        .reduce((a, b) -> a + ", " + b)
                        .orElse("none");
        player.sendRichMessage("<gold>Zones:</gold> " + names);
        return true;
    }

    private boolean status(CommandSender sender, String[] args) {
        Player target =
                args.length >= 2
                        ? plugin.getServer().getPlayerExact(args[1])
                        : sender instanceof Player player ? player : null;
        if (target == null) {
            sender.sendMessage("Player not found.");
            return true;
        }
        var stats = plugin.stats().get(target.getUniqueId());
        String zone = plugin.players().zone(target).map(Zone::id).orElse("none");
        sender.sendRichMessage(
                "<gold>Player:</gold> "
                        + target.getName()
                        + "\n<gold>Zone:</gold> "
                        + zone
                        + "\n<gold>Kills:</gold> "
                        + stats.kills
                        + " <gold>Deaths:</gold> "
                        + stats.deaths
                        + " <gold>Streak:</gold> "
                        + stats.streak
                        + " <gold>Best:</gold> "
                        + stats.maxStreak);
        return true;
    }

    private boolean kit(Player player, String[] args) {
        if (args.length < 3) return kitHelp(player);
        String name = args[2];
        return switch (args[1].toLowerCase(Locale.ROOT)) {
            case "create" -> {
                player.sendRichMessage(
                        plugin.kits().create(name)
                                ? "<green>Kit created."
                                : "<red>That kit exists.");
                yield true;
            }
            case "delete" -> {
                player.sendRichMessage(
                        plugin.kits().delete(name) ? "<green>Kit deleted." : "<red>Unknown kit.");
                yield true;
            }
            case "edit" -> {
                Kit kit = plugin.kits().get(name);
                if (kit == null) player.sendRichMessage("<red>Unknown kit.");
                else player.openInventory(plugin.kits().openEditor(kit));
                yield true;
            }
            case "save" -> {
                plugin.kits().save();
                player.sendRichMessage("<green>Kit data saved. Closing an editor also saves it.");
                yield true;
            }
            default -> kitHelp(player);
        };
    }

    private boolean reload(Player player) {
        plugin.reloadConfig();
        plugin.configs().reload();
        plugin.reloadStorage();
        plugin.rules().reload();
        plugin.zones().load();
        plugin.kits().load();
        plugin.stats().load();
        plugin.kitRotation().reload();
        plugin.holograms().load();
        player.sendRichMessage("<green>EasyPvpZone reloaded.");
        return true;
    }

    private boolean help(CommandSender sender) {
        sender.sendMessage(
                plugin.format(
                        plugin.configs()
                                .messages()
                                .getString(
                                        "messages.command-help",
                                        "&6EasyPvpZone\n&f/epz <arena> &7- Teleport to arena")));
        return true;
    }

    private boolean kitHelp(Player player) {
        player.sendMessage(
                plugin.format(
                        "&b&lKit Commands\n&f/epz kit create <name> &7- Create kit\n&f/epz kit edit <name> &7- Open kit editor\n&f/epz kit save <name> &7- Save kit data\n&f/epz kit delete <name> &7- Delete kit"));
        return true;
    }

    private boolean zoneKitHelp(Player player) {
        player.sendMessage(
                plugin.format(
                        "&6&lZone Kit Commands\n&f/epz zonekit <arena> <kit|none> &7- Set current kit\n&f/epz zonekit add <arena> <kit> &7- Add rotating kit\n&f/epz zonekit remove <arena> <kit> &7- Remove rotating kit\n&f/epz zonekit list <arena> &7- List arena kits\n&f/epz zone nextkit <arena> &7- Skip to the next kit\n&f/epz zone stop <arena> &7- Stop the arena\n&f/epz zone start <arena> &7- Start a stopped arena"));
        return true;
    }

    private boolean hologramHelp(Player player) {
        player.sendMessage(
                plugin.format(
                        "&d&lHologram Commands\n&f/epz hologram list &7- List holograms\n&f/epz hologram create <id> &7- Create above your head\n&f/epz hologram remove <id> &7- Delete hologram\n&f/epz hologram move <id> [yaw] &7- Move above your head\n&f/epz hologram move <id> <x> <y> <z> <yaw> &7- Set exact position and facing\n&f/epz hologram facing <id> <yaw> &7- Set facing in degrees"));
        return true;
    }

    private boolean usage(Player player, String text) {
        player.sendMessage(plugin.format("&cUsage: &f" + text + "&7. Use &f/epz &7for help."));
        return true;
    }

    private int lineNumber(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            return -1;
        }
    }

    private String lineResult(boolean changed, String action) {
        return changed
                ? "<green>Hologram line " + action + "."
                : "<red>Unknown hologram or line number.";
    }

    private String join(String[] values, int start) {
        return String.join(" ", java.util.Arrays.copyOfRange(values, start, values.length));
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1)
            return matches(
                    args[0],
                    java.util.stream.Stream.concat(
                                    List.of(
                                            "setspawn",
                                            "hologram",
                                            "regionmode",
                                            "regionheight",
                                            "createzone",
                                            "zoneheight",
                                            "zonekit",
                                            "zone",
                                            "deletezone",
                                            "list",
                                            "status",
                                            "kit",
                                            "reload")
                                            .stream(),
                                    plugin.zones().all().stream().map(Zone::id))
                            .toList());
        if (args.length == 2 && args[0].equalsIgnoreCase("zone"))
            return matches(args[1], List.of("start", "stop", "nextkit"));
        if (args.length == 3 && args[0].equalsIgnoreCase("zone"))
            return matches(args[2], plugin.zones().all().stream().map(Zone::id).toList());
        if (args.length == 2 && args[0].equalsIgnoreCase("regionmode"))
            return matches(args[1], List.of("square", "manual"));
        if (args.length == 2 && args[0].equalsIgnoreCase("kit"))
            return matches(args[1], List.of("create", "edit", "save", "delete"));
        if (args.length == 3
                && args[0].equalsIgnoreCase("kit")
                && !args[1].equalsIgnoreCase("create"))
            return matches(args[2], plugin.kits().all().stream().map(Kit::name).toList());
        if (args.length == 2 && args[0].equalsIgnoreCase("deletezone"))
            return matches(args[1], plugin.zones().all().stream().map(Zone::id).toList());
        if (args.length == 2 && args[0].equalsIgnoreCase("zoneheight"))
            return matches(args[1], plugin.zones().all().stream().map(Zone::id).toList());
        if (args.length == 2 && args[0].equalsIgnoreCase("zonekit"))
            return matches(
                    args[1],
                    java.util.stream.Stream.concat(
                                    java.util.stream.Stream.of("add", "remove", "list"),
                                    plugin.zones().all().stream().map(Zone::id))
                            .toList());
        if (args.length == 3
                && args[0].equalsIgnoreCase("zonekit")
                && (args[1].equalsIgnoreCase("add")
                        || args[1].equalsIgnoreCase("remove")
                        || args[1].equalsIgnoreCase("list")))
            return matches(args[2], plugin.zones().all().stream().map(Zone::id).toList());
        if (args.length == 3 && args[0].equalsIgnoreCase("zonekit"))
            return matches(args[2], plugin.kits().all().stream().map(Kit::name).toList());
        if (args.length == 4
                && args[0].equalsIgnoreCase("zonekit")
                && (args[1].equalsIgnoreCase("add") || args[1].equalsIgnoreCase("remove")))
            return matches(args[3], plugin.kits().all().stream().map(Kit::name).toList());
        if (args.length == 2 && args[0].equalsIgnoreCase("setspawn"))
            return matches(args[1], plugin.zones().all().stream().map(Zone::id).toList());
        if (args.length == 2 && args[0].equalsIgnoreCase("hologram"))
            return matches(
                    args[1],
                    List.of(
                            "list",
                            "create",
                            "remove",
                            "move",
                            "setline",
                            "addline",
                            "removeline",
                            "facing"));
        if (args.length == 3
                && args[0].equalsIgnoreCase("hologram")
                && !args[1].equalsIgnoreCase("create"))
            return matches(
                    args[2],
                    plugin.holograms().all().stream().map(hologram -> hologram.id()).toList());
        return List.of();
    }

    private List<String> matches(String input, List<String> values) {
        return values.stream()
                .filter(value ->
                        value.toLowerCase(Locale.ROOT).startsWith(input.toLowerCase(Locale.ROOT)))
                .toList();
    }
}
