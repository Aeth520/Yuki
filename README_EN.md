<div align="center">

# Yuki

**A high-performance Minecraft anti-cheat plugin based on PacketEvents**

English | [简体中文](./README.md)

</div>

## Overview

Yuki is a Minecraft server-side anti-cheat plugin built around a prediction engine: it fully reproduces the client's movement, physics and fluid simulation, then compares the reported position against the predicted one every tick to identify cheats precisely. The design goals are low false positives, explainability and operability — every check has its own thresholds, exemptions and replay record.

## Features

- **Prediction Engine**: Full simulation of client movement, physics, fluids, and vehicles
- **Comprehensive Checks**: 200+ checks across Movement, Combat, Player, Scaffold, Chat, and MultiActions categories
- **Multi-Version Support**: Supports Minecraft 1.8 through the latest version (bundled PacketEvents 2.14.0, covering 1.8.8 ~ 26.3), compatible with ViaVersion protocol translation
- **Multi-Language**: Built-in Chinese and English language packs
- **Platform Abstraction**: Platform-agnostic API layer (AntiCheatUser, EventBus) for easy extension to Velocity and other proxies
- **Storage Abstraction**: Supports SQLite, MySQL, H2, and MongoDB with BackendRegistry for custom backends
- **Feature Flags**: Runtime toggling of check categories and features
- **Discord Webhook**: Push violation alerts to Discord
- **Diagnostic Dump**: Export plugin state as JSON for troubleshooting
- **Performance Monitoring**: Real-time TPS, MSPT, and check execution statistics

## Requirements

| Dependency | Version |
|------------|---------|
| Java | 17+ |
| Minecraft | 1.8 ~ latest |
| Server | Paper / Spigot (Paper recommended) |
| PacketEvents | Bundled (2.14.0) |

> **About the Java version**: Yuki itself is compiled for Java 17, so **the JVM running the server must be Java 17 or newer**.
> Old servers below 1.17 officially support only up to Java 16; in practice **Spigot / PandaSpigot 1.8.8 and Spigot 1.9.4 start and run fine on Java 17**,
> but Paper 1.16.5 and older ship a hard Java check in the launcher (`Only up to Java 16 is supported`) — use the matching Spigot build for those.
> 1.20.5+ requires Java 21+, and 26.1+ requires Java 25+ (that is a server requirement, unrelated to Yuki).

**Verified to start without errors**: PandaSpigot 1.8.8, Spigot 1.9.4, Paper 1.12.2, Paper 1.17.1, Paper 1.20.4, Paper 1.20.6, Paper 1.21.7, Paper 1.21.11, Paper 26.3.

### Performance and JVM flags (optional)

Yuki uses JDK's SIMD incubator module for vector math when it is available. **It runs fine without the flag below** (it falls back to a scalar implementation — identical behaviour, just slightly slower):

```
--add-modules jdk.incubator.vector
```

Add it to the JVM arguments of your start script, for example:

```bat
java -Xms4G -Xmx4G --add-modules jdk.incubator.vector -jar paper.jar nogui
```

The module is available since JDK 16 and is an incubator module, so you will see an incubator warning at startup — that is expected.

### Platform support

- **Paper family** (Paper / Purpur and forks): fully supported; TickEndEvent is used for more precise timing.
- **Spigot / CraftBukkit family**: fully supported, falling back to tick-boundary handling.

This plugin is built on the single-main-thread Bukkit scheduling model; do not run it on servers that use regionised multi-threaded scheduling.

## Installation

1. Download the latest `Yuki-<version>.jar` from [Releases](https://github.com/Aeth520/Yuki/releases)
2. Place the jar file in your server's `plugins/` directory
3. Start the server - configuration files will be auto-generated
4. Modify files in `plugins/Yuki/` as needed

## Commands

Main command: `/yuki` (alias `/yk`)

| Subcommand | Description | Permission |
|------------|-------------|------------|
| `help` | Show help | `yuki.commands` |
| `reload` | Reload configuration | `yuki.commands` |
| `alerts` | Toggle alert display | `yuki.commands.alert` |
| `spectate` / `spec` | Spectate a player | `yuki.commands.spectate` |
| `stopspectate` / `stopspec` | Stop spectating | `yuki.commands.stopspectating` |
| `freeze` | Freeze a player | `yuki.commands.freeze` |
| `unfreeze` | Unfreeze a player | `yuki.commands.freeze` |
| `setback` | Force setback a player | `yuki.commands.setback` |
| `mitigate` | Mitigation management | `yuki.commands.mitigate` |
| `verbose` | Toggle verbose output | `yuki.commands` |
| `perf` / `benchmark` | Performance monitor stats | `yuki.commands` |
| `debug` | Debug mode | `yuki.commands` |
| `profile` | Player profile | `yuki.commands` |
| `log` / `logs` | Violation log query | `yuki.commands` |
| `history` / `hist` | History records | `yuki.commands` |
| `dump` | Export diagnostic dump | `yuki.commands.dump` |
| `features` | Feature flag management | `yuki.commands.features` |
| `discordtest` | Test Discord Webhook | `yuki.commands` |
| `crash` | Crash player's client | `yuki.commands` |
| `decrypt` | Decrypt operation | `yuki.commands.decrypt` |

## Permissions

| Permission Node | Description | Default |
|-----------------|-------------|---------|
| `yuki.staff` | Staff permission (includes all sub-permissions below) | op |
| `yuki.commands` | Basic command permission | op |
| `yuki.exempt` | Exempt from all checks | op |
| `yuki.exempt.cancel` | Exempt from event cancellation | op |
| `yuki.exempt.setback` | Exempt from setback | op |
| `yuki.exempt.highpingkick` | Exempt from high-ping kick | op |
| `yuki.antiplugin` | Plugin list disguise | op |
| `yuki.brand` | View client brand | op |

## Check Categories

### Movement Checks
- **Elytra**: A-K, detects flight cheats
- **GroundSpoof**: A-C
- **NoSlow**: A-G
- **Sprint**: A-C (in water / wall collision / gliding)
- **Vehicle**: Fly A-B, NoSaddle A-B
- **MovementValidation**

### Combat Checks
- **Aim**: A-W (23 checks), includes statistical analysis Analysis A-H
- **KillAura**: A-M
- **Reach**: A-E
- **Velocity**: A-F
- **AutoBlock**: A-G

### Player Checks
- **AutoClicker**: A-T
- **BadPackets**: A-AA
- **Scaffold**: A-K
- **Timer**: A-AA
- **Crash**: A-M
- **Inventory**: A-N
- **PingSpoof**: A-F
- **Baritone**: A-D
- **FastBreak** / **FastPlace** / **FarBreak** and other break/place checks
- **MultiActions**: A-G
- **Exploit**: A-G

### Misc Checks
- **Chat**: A-D
- **Spam**: A-B
- **Client**: A
- **GhostBlock** mitigation
- **Visual**: Equipment/metadata hiding

## Configuration

Configuration files are located in `plugins/Yuki/`:

| File | Description |
|------|-------------|
| `settings.yml` | Main config (language, output, feature flags, mitigations, etc.) |
| `check.yml` | Check parameter configuration |
| `punishments.yml` | Punishment configuration |
| `messages.yml` | Message text |
| `database.yml` | Database configuration |
| `models/analysis-h.json` | AnalysisH ML model weights (externally loaded) |

### Database Configuration

```yaml
# database.yml
data-type: sqlite  # sqlite | mysql | h2 | mongodb
```

- **SQLite**: Default, no extra configuration needed
- **MySQL/MariaDB**: Configure host/port/database/username/password
- **H2**: Embedded database
- **MongoDB**: Document-oriented database

### Feature Flags

```yaml
# settings.yml
features:
  checks:
    movement: true
    combat: true
    scaffold: true
    # ...
  performance:
    monitor: true
  discord:
    webhook: false
  dump:
    diagnostic: true
```

Can also be toggled at runtime via `/yuki features` command.

## Optional Hook Plugins

| Plugin | Function |
|--------|----------|
| ViaVersion / ViaBackwards / ViaRewind | Multi-version protocol support |
| Geyser-Spigot | Bedrock Edition player support |
| Floodgate | Bedrock Edition account management |
| PlaceholderAPI | Variable replacement |
| MythicMobs | Mob compatibility |
| MyPet | Pet compatibility |

## Building

```bash
git clone https://github.com/Aeth520/Yuki.git
cd Yuki
./gradlew build
```

Build output: `build/libs/Yuki-<version>.jar`

### Custom Database Driver Packaging

By default, only the SQLite driver is bundled. To include additional drivers:

```bash
./gradlew build -PdbDrivers=mysql,mongodb
```

## Tech Stack

- **Java 17** + **Gradle** (Shadow plugin)
- **PacketEvents 2.14.0**: Packet listening and protocol handling
- **Kyori Adventure**: Text component handling
- **ORMLite**: ORM mapping
- **HikariCP**: Connection pooling
- **Manifold**: Compile-time processor
- **Lombok**: Code simplification

The bootstrap layer uses a "container + composition root + facade + ordered phase table" structure (`ServiceRegistry` / `RootService` / `PluginLoader` / `InitManager`); see [docs/重写说明.md](./docs/重写说明.md) for the design rationale and [docs/wiki/02-lifecycle-bootstrap.md](./docs/wiki/02-lifecycle-bootstrap.md) for the layering details.

## Acknowledgements

This project builds on the following open-source projects and teams, all of which are **actively maintained** — following upstream is the best way to pick up new detections and compatibility fixes:

- [PacketEvents](https://github.com/retrooper/packetevents) - Packet event framework
- [GrimAC](https://github.com/GrimAnticheat/Grim) - Prediction engine base architecture (GPL-3.0 upstream; see the licence notice below)
- [Intave](https://github.com/intave/Intave) - Detection concept references (closed-source commercial plugin; the GitHub repo hosts issues and docs only)

## License

This project is distributed under the **GNU General Public License v3.0**. See [LICENSE](./LICENSE).

> Licence notice: the prediction engine in this project is derived from [GrimAC](https://github.com/GrimAnticheat/Grim) (GPL-3.0). As required by GPL-3.0, that derived portion is likewise licensed under GPL-3.0; the full licence text is in [LICENSE](./LICENSE) and the corresponding source is this repository.

## Links

- [GitHub Repository](https://github.com/Aeth520/Yuki)
- [Issue Tracker](https://github.com/Aeth520/Yuki/issues)
