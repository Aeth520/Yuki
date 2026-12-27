<div align="center">
 <h1>Yuki</h1>
 <p><a href="./README.md">简体中文</a> | <a href="./README_EN.md">English</a></p>

 <div>
  <a href="https://github.com/Aeth520/Yuki/actions/workflows/build.yml">
   <img alt="Build" src="https://img.shields.io/github/actions/workflow/status/Aeth520/Yuki/build.yml?style=flat&logo=github&label=build"/>
  </a>&nbsp;&nbsp;
  <a href="https://github.com/Aeth520/Yuki/releases">
   <img alt="Version" src="https://img.shields.io/github/v/release/Aeth520/Yuki?style=flat&logo=github&label=version"/>
  </a>&nbsp;&nbsp;
  <a href="https://github.com/Aeth520/Yuki/releases">
   <img alt="Downloads" src="https://img.shields.io/github/downloads/Aeth520/Yuki/total?style=flat&logo=github&label=downloads"/>
  </a>&nbsp;&nbsp;
  <a href="./LICENSE">
   <img alt="License" src="https://img.shields.io/github/license/Aeth520/Yuki?style=flat&label=license"/>
  </a>&nbsp;&nbsp;
  <a href="https://github.com/Aeth520/Yuki">
   <img alt="Java" src="https://img.shields.io/badge/java-17%2B-blue?style=flat&logo=openjdk"/>
  </a>
 </div>
 <br>
</div>

Yuki is a server-side Minecraft anti-cheat built on PacketEvents, centred on a prediction engine that replicates client movement physics 1:1.

Yuki re-runs the movement, physics, fluid and vehicle calculations a client would perform, then compares the result tick by tick with the position the player actually reports. If they match, the movement is allowed; if not, Yuki looks closer at which axis is off and by how much. Minecraft 1.8–26.4 is supported, including older clients forwarded through ViaVersion.

The prediction engine is derived from [GrimAC](https://github.com/GrimAnticheat/Grim) and is licensed under GPL-3.0 with its upstream; the checks, storage, commands and API layers are independent implementations.

## Downloads

- Releases: [GitHub Releases](https://github.com/Aeth520/Yuki/releases)
- Per-commit builds: [Actions](https://github.com/Aeth520/Yuki/actions/workflows/build.yml) (Artifacts, not published)

## Requirements & Installation

- Java 17 or newer
- Paper / Spigot (Paper recommended; Spigot-family servers lack `TickEndEvent`, so timing is coarser)
- Server 1.8 – 26.4; when using ViaVersion, install Yuki on the **backend**, not the proxy
- PacketEvents is bundled; no separate installation is needed

Drop `Yuki-<version>.jar` from [Releases](https://github.com/Aeth520/Yuki/releases) into the server's `plugins/` directory. On first start, configuration is generated under `plugins/Yuki/`. See [Build, run and deploy](docs/wiki/14-build-run-deploy.md) for Java version conflicts, startup flags and platform differences.

## Resources

- [Code Wiki](docs/wiki/README.md): architecture, lifecycle, check system, prediction engine, world mirror, storage, commands and API
- [Check list](docs/wiki/16-checks.md): all 248 checks with groups and default gating
- [First-round test checklist](docs/首轮实测清单.md): prioritized verification steps and feedback format (Chinese)
- [Issue tracker](https://github.com/Aeth520/Yuki/issues)

## Why Yuki

### Movement prediction engine

* 1:1 replication of legal client movement: walking, sprinting, jumping, swimming, knockback, cobwebs, bubble columns, and boats, pigs, striders and other vehicles
* Covers both 1.13+ and 1.12- client/server combinations, with collision ordering following the client version
* Version-accurate bounding boxes: for a 1.7–1.8 player a single glass pane is `+`, while on 1.9+ it is `*`; the same applies to clients forwarded through ViaVersion
* Blocks that do not exist in the client version (waterlogged blocks, newer blocks) use ViaVersion's replacement blocks
* The question is "was this position physically possible this tick?", not "did speed exceed a threshold", which means fewer false positives and alerts that say exactly where the mismatch is

### Full-version coverage

* Verified to start on server versions 1.8.8 through 26.4
* Protocol-translated traffic from ViaVersion / ViaBackwards / ViaRewind is evaluated according to the client version
* Version gates, collision boxes and material differences live in the protocol layer instead of branching detection logic

### Asynchronous packet processing

* Movement and combat checks run on Netty threads without occupying main-thread ticks
* Bukkit-side events follow the single-main-thread model; the thread boundaries are documented in [07-protocol-listeners.md](docs/wiki/07-protocol-listeners.md)
* Per-check timings, TPS and MSPT are available with `/yuki perf`

### World mirror and latency compensation

* Every player has a packet-reconstructed world mirror: chunks, blocks, entities and inventory
* World changes are delayed through a transaction queue until visible to the player, so standing on a freshly mined block does not cause false positives
* Setbacks use a teleport snapshot plus transaction acknowledgement; movement stays restrained until the acknowledgement arrives

### False-positive control

* 100 of the 248 checks are marked `experimental` and do not participate by default; the rest must also be referenced by a punishment group, leaving 128 active checks in the default configuration
* Exemption permissions, mitigations and setbacks can be toggled independently
* Alerts are throttled by default, and when verbose and alerts are both enabled the same alert is sent only once

## Commands & Permissions

The main command is `/yuki`, alias `/yk`. Full subcommands, arguments and permission nodes are in [11-commands.md](docs/wiki/11-commands.md).

| Command | Description |
|---------|-------------|
| `/yuki alerts` | Toggle alerts |
| `/yuki verbose` | Toggle verbose output |
| `/yuki spectate <player>` | Spectate a player |
| `/yuki setback <player>` | Manually setback a player |
| `/yuki perf` | TPS / MSPT / per-check timings |
| `/yuki history <player>` | Violation history |
| `/yuki dump` | Export a diagnostic dump |
| `/yuki features` | Feature flags |

| Permission | Description | Default |
|------------|-------------|---------|
| `yuki.staff` | Staff command access | op |
| `yuki.exempt` | Exempt from all checks | op |
| `yuki.exempt.setback` | Exempt from setbacks | false |
| `yuki.exempt.highpingkick` | Exempt from high-ping kicks | op |

## Configuration

| File | Description |
|------|-------------|
| `settings.yml` | Main configuration: language, output, feature flags, mitigations |
| `check.yml` | Check parameters |
| `punishments.yml` | Punishment groups and commands |
| `messages.yml` | Message text |
| `database.yml` | Database connection |
| `models/rotation-model.json` | Weights for the rotation checks; edit and run `/yuki reload` |

SQLite, MySQL, H2 and MongoDB are supported, with SQLite working out of the box. You can also plug in your own backend through `BackendRegistry`. Configuration reference: [08-config-i18n.md](docs/wiki/08-config-i18n.md) and [09-punishment-alerts.md](docs/wiki/09-punishment-alerts.md).

## Compiling From Source

```bash
git clone https://github.com/Aeth520/Yuki.git
cd Yuki
./gradlew build
```

The jar is written to `build/libs/Yuki-<version>.jar`. Only the SQLite driver is bundled by default; select additional database drivers at build time:

```bash
./gradlew build -PdbDrivers=mysql,mongodb
```

## Credits

These projects are referenced by, or form the foundation of, Yuki. Following upstream for new detections and compatibility fixes is worthwhile:

- [PacketEvents](https://github.com/retrooper/packetevents): packet event framework
- [GrimAC](https://github.com/GrimAnticheat/Grim): upstream prediction-engine architecture, GPL-3.0
- [Intave](https://github.com/intave/Intave): reference for detection ideas. Its source is publicly readable but licensed under [PolyForm Perimeter 1.0.0](https://polyformproject.org/licenses/perimeter/1.0.0), a non-open-source licence that restricts redistribution and incorporation into other products; it is not an open-source dependency

## License

Released under the GNU General Public License v3.0; the full text is in [LICENSE](./LICENSE).

The prediction engine is derived from [GrimAC](https://github.com/GrimAnticheat/Grim). As required by GPL-3.0, that derived portion is licensed under GPL-3.0 as well, and this repository is its source.

## Links

- [GitHub Repository](https://github.com/Aeth520/Yuki)
- [Issue Tracker](https://github.com/Aeth520/Yuki/issues)
- [Changelog](./CHANGELOG.md)
