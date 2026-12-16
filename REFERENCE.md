# EasyPvpZone command, permission and API reference

Paper · v1.0.0 · [nob_boy](https://github.com/nobboym) · [Setup](README.md) · [Latest release](https://github.com/nobboym/EasyPvpZone/releases/latest)

[Commands](#commands) · [Permissions](#permissions) · [Integrations and API](#integrations-and-api) · [Placeholders](#placeholders)

## Commands

The status command and arena teleport are public. Run administration commands in game as a player. Avoid giving an arena the same name as a subcommand, because arena lookup runs first.

### Registered commands

| Command | Aliases | Base access |
| --- | --- | --- |
| `/epz` | — | See actions |

### Actions

Use the base permission above together with the action permission where both apply.

| Usage | Action permission | Purpose |
| --- | --- | --- |
| `/epz <arena>` | Public | Teleport to the spawn of an active arena. |
| `/epz status [player]` | Public | Inspect an online player’s status and statistics. |
| `/epz regionmode <square\|manual>` | `easypvpzone.admin` | Configure the current selection. |
| `/epz regionheight <minY> <maxY>` | `easypvpzone.admin` | Configure the current selection. |
| `/epz createzone <id> [minY maxY]` | `easypvpzone.admin` | Manage arena bounds and spawn points. |
| `/epz deletezone <id>` | `easypvpzone.admin` | Manage arena bounds and spawn points. |
| `/epz zoneheight <id> <minY> <maxY>` | `easypvpzone.admin` | Manage arena bounds and spawn points. |
| `/epz setspawn <arena>` | `easypvpzone.admin` | Manage arena bounds and spawn points. |
| `/epz list` | `easypvpzone.admin` | Manage arena bounds and spawn points. |
| `/epz zone <start\|stop\|nextkit> <arena>` | `easypvpzone.admin` | Control an arena or advance its kit rotation. |
| `/epz kit <create\|edit\|save\|delete> <name>` | `easypvpzone.admin` | Manage a kit. |
| `/epz zonekit <arena> <kit\|none>` | `easypvpzone.admin` | Manage the current kit and rotation. |
| `/epz zonekit <add\|remove> <arena> <kit>` | `easypvpzone.admin` | Manage the current kit and rotation. |
| `/epz zonekit list <arena>` | `easypvpzone.admin` | Manage the current kit and rotation. |
| `/epz hologram list` | `easypvpzone.admin` | Manage holograms and their positions. |
| `/epz hologram <create\|remove> <id>` | `easypvpzone.admin` | Manage holograms and their positions. |
| `/epz hologram move <id> [yaw]` | `easypvpzone.admin` | Manage holograms and their positions. |
| `/epz hologram move <id> <x> <y> <z> <yaw>` | `easypvpzone.admin` | Manage holograms and their positions. |
| `/epz hologram facing <id> <yaw>` | `easypvpzone.admin` | Manage holograms and their positions. |
| `/epz hologram setline <id> <line> <text>` | `easypvpzone.admin` | Manage hologram text. |
| `/epz hologram addline <id> <text>` | `easypvpzone.admin` | Manage hologram text. |
| `/epz hologram removeline <id> <line>` | `easypvpzone.admin` | Manage hologram text. |
| `/epz reload` | `easypvpzone.admin` | Apply configuration changes. |

## Permissions

In [plugin.yml](src/main/resources/plugin.yml), `true` grants a node by default, `op` grants it to operators and `false` requires an explicit or inherited grant.

| Node or pattern | Default or source | Purpose |
| --- | --- | --- |
| `easypvpzone.admin` | `op` | Allows all EasyPvpZone administration commands. |
| `easypvpzone.bypass` | `op` | Bypasses EasyPvpZone's protection rules for blocks, items, inventory, damage, and interactions. |

## Integrations and API

| Service | Role | Details |
| --- | --- | --- |
| `PlaceholderAPI` | Optional | Publishes zone, player and leaderboard values. |
| `YAML / MySQL` | Storage | Choose local or database storage. |

Call the static methods on `dev.easypvpzone.api.EasyPvpZoneAPI` after the plugin enables. The plugin handles initialization. Empty optionals indicate that the requested zone or kit is unavailable.

### [`dev.easypvpzone.api.EasyPvpZoneAPI`](src/main/java/dev/easypvpzone/api/EasyPvpZoneAPI.java)

~~~java
static boolean isInZone(Player player);
static Optional<Zone> getZone(Player player);
static Optional<Zone> getZone(String zoneId);
static Optional<String> getCurrentKit(Player player);
static Optional<String> getCurrentKit(String zoneId);
static Optional<String> getNextKit(String zoneId);
static long getNextKitChangeSeconds();
static long getKills(Player player);
static long getDeaths(Player player);
static long getStreak(Player player);
~~~

### Events

| Class | Type | Accessors |
| --- | --- | --- |
| [`dev.easypvpzone.event.PlayerEnterPvpZoneEvent`](src/main/java/dev/easypvpzone/event/PlayerEnterPvpZoneEvent.java) | Paper event | `Player getPlayer(), Zone getZone()` |
| [`dev.easypvpzone.event.PlayerKillInZoneEvent`](src/main/java/dev/easypvpzone/event/PlayerKillInZoneEvent.java) | Paper event | `Player getKiller(), Player getVictim(), Zone getZone()` |
| [`dev.easypvpzone.event.PlayerLeavePvpZoneEvent`](src/main/java/dev/easypvpzone/event/PlayerLeavePvpZoneEvent.java) | Paper event | `Player getPlayer(), Zone getZone()` |
| [`dev.easypvpzone.event.PlayerStreakChangeEvent`](src/main/java/dev/easypvpzone/event/PlayerStreakChangeEvent.java) | Paper event | `Player getPlayer(), long getOldStreak(), long getNewStreak()` |

## Placeholders

Use a zone ID in `%epz_<zone>.players%`. Leaderboards accept ranks starting at 1, for example `%epz_stats_top_name_kills_1%`. Supported single-part metrics include `kill`, `kills`, `death`, `deaths`, `assist`, `assists`, `assistance`, `streak`, `maxstreak`, `beststreak`, `time`, `playtime`.

Local tokens only work in the corresponding plugin templates. Their available values depend on the event or menu.

| Token or pattern | Provider | Value |
| --- | --- | --- |
| `%epz_total_kills%` | PlaceholderAPI | Total kills. |
| `%epz_total_players%` | PlaceholderAPI | Players online across the server. |
| `%epz_active_zones%` | PlaceholderAPI | Active zones. |
| `%epz_player%` | PlaceholderAPI | Player. |
| `%epz_status%` | PlaceholderAPI | Returns safe or pvp. |
| `%epz_zone%` | PlaceholderAPI | Current zone ID or none. |
| `%epz_zone_name%` | PlaceholderAPI | Current zone ID or none. |
| `%epz_in_pvp%` | PlaceholderAPI | Whether this player is in a zone. |
| `%epz_kills%` | PlaceholderAPI | Kills. |
| `%epz_deaths%` | PlaceholderAPI | Deaths. |
| `%epz_assists%` | PlaceholderAPI | Assists. |
| `%epz_assistance%` | PlaceholderAPI | Assistance. |
| `%epz_kdr%` | PlaceholderAPI | Kdr. |
| `%epz_streak%` | PlaceholderAPI | Streak. |
| `%epz_streak_max%` | PlaceholderAPI | Streak max. |
| `%epz_best_streak%` | PlaceholderAPI | Best streak. |
| `%epz_pvp_time%` | PlaceholderAPI | Pvp time. |
| `%epz_pvp_time_seconds%` | PlaceholderAPI | Pvp time seconds. |
| `%epz_arrow_cooldown%` | PlaceholderAPI | Arrow cooldown in seconds. |
| `%epz_zone_players%` | PlaceholderAPI | Zone players. |
| `%epz_currentkit%` | PlaceholderAPI | Current player kit. |
| `%epz_<zone>.name%` | PlaceholderAPI | Zone ID. |
| `%epz_<zone>.currentkit%` | PlaceholderAPI | Assigned kit. |
| `%epz_<zone>.nextkit%` | PlaceholderAPI | Next kit in the rotation. |
| `%epz_<zone>.nextkittime%` | PlaceholderAPI | Time to the next rotation. |
| `%epz_<zone>.nextkittime_seconds%` | PlaceholderAPI | Seconds to the next rotation. |
| `%epz_<zone>.players%` | PlaceholderAPI | Players in this zone. |
| `%epz_<zone>.streak%` | PlaceholderAPI | Current streak for the requesting player. |
| `%epz_stats_top_name_<metric>_<rank>%` | PlaceholderAPI | Player name at this leaderboard position. |
| `%epz_stats_top_name_<rank>_<metric>%` | PlaceholderAPI | Player name at this leaderboard position. |
| `%epz_stats_top_number_<metric>_<rank>%` | PlaceholderAPI | Numeric score at this leaderboard position. |
| `%epz_stats_top_number_<rank>_<metric>%` | PlaceholderAPI | Numeric score at this leaderboard position. |
| `%epz_stats_top_score_<metric>_<rank>%` | PlaceholderAPI | Numeric score at this leaderboard position. |
| `%epz_stats_top_score_<rank>_<metric>%` | PlaceholderAPI | Numeric score at this leaderboard position. |

### Local template tokens

`%killer%`, `%player%`, `%seconds%`, `%streak%`, `%victim%`, `%weapon%`, `%zone%`

[Back to setup](README.md) · [All plugins by nob_boy](https://github.com/nobboym)
