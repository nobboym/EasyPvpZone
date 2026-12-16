# EasyPvpZone

**Minecraft Paper plugin** · Java 21 · v1.0.0 · [nob_boy](https://github.com/nobboym)

[Download the latest JAR](https://github.com/nobboym/EasyPvpZone/releases/latest) · [Commands, permissions and API](REFERENCE.md) · [All plugins](https://github.com/nobboym)

**PvP arenas with rotating kits, holograms and leaderboards.** Define PvP arenas with separate rules, kits, statistics and holograms. Staff can select regions in game and change the kit rotation without editing the arena coordinates by hand.

## Using EasyPvpZone

Start with `/epz regionmode square` and the configured selection item. Use `/epz list` and `/epz status` to check the zones.

Give `easypvpzone.admin` to arena managers. `/epz reload` applies file edits. `easypvpzone.bypass` exempts a player from zone restrictions.

## Configuration

Use `config.yml` for selection, storage, kits and holograms. `pvp.yml` controls the rules. `actions.yml` and `messages.yml` control responses.

[actions.yml](src/main/resources/actions.yml) · [config.yml](src/main/resources/config.yml) · [messages.yml](src/main/resources/messages.yml) · [pvp.yml](src/main/resources/pvp.yml)

## Build and install

PlaceholderAPI is optional. YAML storage works without a database. Set the MySQL connection locally before selecting `MYSQL`.

1. Install JDK 21 and Gradle 8.12.
2. Run `gradle build` from the repository root.
3. Copy the JAR from `build/libs/` to the Paper `plugins/` directory and restart the server.
