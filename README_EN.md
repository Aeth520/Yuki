<div align="center">

# Yuki

A Minecraft anti-cheat plugin built on PacketEvents

English | [简体中文](./README.md)

</div>

## What this is

Yuki is a server-side anti-cheat plugin, and the core of it is a movement prediction engine.

The idea is not complicated. Yuki re-runs the client's own movement, physics, fluid and vehicle maths, then compares where the player says they are against where they should be, tick by tick. If the two line up, the player carries on. If they don't, Yuki looks closer.

Plain thresholds were the alternative, and they fail at both ends. A normal player who lags for a moment or takes knockback can briefly exceed a speed limit; a cheat client that stays just under the limit never trips it at all. Prediction asks a different question — is this position physically possible — which means fewer false positives, and alerts you can actually explain: which tick, by how much, and on which axis.

Movement is the main event, but there are also combat, player-behaviour and misc checks. 248 in total, though only 128 of them actually run under the default configuration — see "The checks" below.

## What's in it

- A movement prediction engine covering walking, sprinting, jumping, elytra, vehicles and fluids
- 248 checks across four domains: movement, combat, player, misc (128 active by default)
- Minecraft 1.8 through the latest version, with PacketEvents 2.15.1 bundled and ViaVersion-style protocol translation supported
- Chinese and English language packs built in
- SQLite, MySQL, H2 and MongoDB out of the box, plus a `BackendRegistry` for your own backend
- A platform-agnostic API layer (`api/AntiCheatUser`, `api/PlayerAPI` and the `api/events` set), so porting to a proxy like Velocity doesn't mean rewriting the checks
- Checks can be switched on and off at runtime, no restart
- Violation alerts pushed to Discord
- Runtime state can be dumped to JSON, which beats digging through logs
- TPS, MSPT and per-check timing statistics

## Requirements

| Dependency | Version |
|------------|---------|
| Java | 17+ |
| Minecraft | 1.8 ~ latest |
| Server | Paper / Spigot (Paper recommended) |
| PacketEvents | Bundled (2.15.1) |

Yuki is compiled for Java 17, so the JVM running the server has to be 17 or newer.

That collides with some older servers: anything below 1.17 officially supports Java 16 at most. In practice PandaSpigot 1.8.8 and Spigot 1.9.4 do start on Java 17. Paper 1.16.5 and older are the problem — the launcher has a hard version check and fails with `Only up to Java 16 is supported`, so use the matching Spigot build for those. Separately, 1.20.5+ needs Java 21+ and 26.1+ needs Java 25+; that's the server's requirement, nothing to do with Yuki.

Verified to start cleanly, with no errors in the log: PandaSpigot 1.8.8, Spigot 1.9.4, Paper 1.12.2, Paper 1.17.1, Paper 1.20.4, Paper 1.20.6, Paper 1.21.7, Paper 1.21.11, Paper 26.3, Paper 26.4.1.

### JVM flag (optional)

Vector maths uses the JDK's SIMD incubator module when it's available. It runs without the flag too — it just falls back to a scalar implementation, same behaviour, a little slower:

```
--add-modules jdk.incubator.vector
```

Drop it into the JVM arguments of your start script:

```bat
java -Xms4G -Xmx4G --add-modules jdk.incubator.vector -jar paper.jar nogui
```

The module has shipped since JDK 16 and is an incubator, so one warning line at startup is normal.

### Platform notes

On the Paper family (Paper, Purpur and their forks) Yuki hooks TickEndEvent and gets slightly more precise timing. On Spigot and CraftBukkit that event doesn't exist, so it falls back to tick boundaries — the checks still work, they're just a bit coarser.

The plugin is written against Bukkit's single-main-thread model. Don't run it on a server that uses regionised multithreaded scheduling.

## Installation

1. Grab the latest `Yuki-<version>.jar` from [Releases](https://github.com/Aeth520/Yuki/releases)
2. Drop it into your server's `plugins/` directory
3. Start the server; the config files generate themselves
4. Edit what you need under `plugins/Yuki/`

## Commands

Main command is `/yuki`, alias `/yk`.

| Subcommand | Description | Permission |
|------------|-------------|------------|
| `help` | Show help | `yuki.commands` |
| `reload` | Reload configuration | `yuki.commands` |
| `alerts` | Toggle alert display | `yuki.commands.alert` |
| `spectate` / `spec` | Spectate a player | `yuki.commands.spectate` |
| `stopspectate` / `stopspec` | Stop spectating | `yuki.commands.stopspectating` |
| `freeze` | Freeze a player | `yuki.commands.freeze` |
| `unfreeze` | Unfreeze a player | `yuki.commands.freeze` |
| `setback` | Force a setback | `yuki.commands.setback` |
| `mitigate` | Mitigation management | `yuki.commands.mitigate` |
| `verbose` | Toggle verbose output | `yuki.commands` |
| `perf` / `benchmark` | Performance monitor stats | `yuki.commands` |
| `debug` | Debug mode | `yuki.commands` |
| `profile` | Player profile | `yuki.commands` |
| `log` / `logs` | Violation log query | `yuki.commands` |
| `history` / `hist` | History records | `yuki.commands` |
| `dump` | Export a diagnostic dump | `yuki.commands.dump` |
| `features` | Feature flag management | `yuki.commands.features` |
| `discordtest` | Test the Discord webhook | `yuki.commands` |
| `crash` | Crash the player's client | `yuki.commands` |
| `decrypt` | Decrypt operation | `yuki.commands.decrypt` |

## Permissions

| Permission Node | Description | Default |
|-----------------|-------------|---------|
| `yuki.staff` | Staff command permissions (excludes `yuki.exempt.setback`) | op |
| `yuki.commands` | Basic command permission | op |
| `yuki.exempt` | Exempt from all checks | op |
| `yuki.exempt.cancel` | Exempt from event cancellation | op |
| `yuki.exempt.setback` | Exempt from setback | false |
| `yuki.exempt.highpingkick` | Exempt from high-ping kick | op |
| `yuki.antiplugin` | Plugin list disguise | op |
| `yuki.brand` | View client brand | op |

## The checks

All 248, grouped by domain and sub-domain. The names below are `@CheckData(name=...)` — the config keys, and what `punishments` matches against under `checks:`. They match the class names except `PacketOrder`, whose class is `PacketPostOrder`.

**Installing the plugin does not mean all of them run.** Of the 248 checks, 100 are marked `experimental = true`; among the other 148, 20 are not referenced by any punishment group in `punishments.yml`. The two gates are independent: a check with no punishment-group reference (32 in total, 12 of which are also experimental) needs one; an experimental check additionally needs either `function.experimental: true` or, preferably, its own name in `function.experimental-checks: ["RotationModelInference"]` (exact, case-insensitive, and still requires a punishment-group reference). Only when both are satisfied does it run, so **128 checks** are active under the default configuration. The full list and per-check trigger instructions are in [docs/云服务器实测清单.md](./docs/云服务器实测清单.md); the prioritized first-round test steps and feedback format are in [docs/首轮实测清单.md](./docs/首轮实测清单.md).

`Phase`, the movement-prediction intersection check added in 26.12, has not yet been measured on real client/server version combinations. It is marked experimental and off by default; opt in with `function.experimental-checks: ["Phase"]` for validation.

### Movement (31)

| Group | Count | Checks |
|-------|-------|--------|
| Elytra | 11 | `ElytraFlying`, `ElytraFrequency`, `ElytraGlideState`, `ElytraGround`, `ElytraLevitation`, `ElytraMotionChange`, `ElytraNoItem`, `ElytraNoJump`, `ElytraPitchDown`, `ElytraVehicle`, `ElytraWater` |
| No-slow | 7 | `NoSlowBlindness`, `NoSlowBlocking`, `NoSlowExploit`, `NoSlowSneak`, `NoSlowSneakWalk`, `NoSlowUseItem`, `NoSlowWeb` |
| Sprint | 4 | `SprintBlindness`, `SprintGliding`, `SprintWall`, `SprintWater` |
| Vehicle | 4 | `VehicleFlyDrift`, `VehicleFlyMotion`, `VehicleNoSaddle`, `VehicleSaddleState` |
| Ground | 3 | `GroundMath`, `GroundNoFall`, `GroundStats` |
| Movement validation | 2 | `MovementValidation`, `Phase` |

### Combat (84)

| Group | Count | Checks |
|-------|-------|--------|
| Rotation / aim | 31 | `RotationAngleStall`, `RotationAxisDeviation`, `RotationConsistencyScore`, `RotationDerivativeFlow`, `RotationDivisorRows`, `RotationDualDeviation`, `RotationEntropyDrift`, `RotationEntropySpike`, `RotationFarSnap`, `RotationGcdCollapse`, `RotationGcdRatio`, `RotationGcdShift`, `RotationIntegerRepeat`, `RotationJerkProfile`, `RotationModelInference`, `RotationModuleFusion`, `RotationModuloResidue`, `RotationMouseDelta`, `RotationOutlierDensity`, `RotationOutlierRank`, `RotationPathDeviation`, `RotationPitchAccel`, `RotationPitchFlat`, `RotationSensitivityGrid`, `RotationSnapLock`, `RotationStrategyChain`, `RotationThresholdRatio`, `RotationVariancePolarity`, `RotationYawAccel`, `RotationYawOnly`, `RotationYawPitchRatio` |
| Auto-clicker | 19 | `ClickerAverageInterval`, `ClickerAverageSpread`, `ClickerBadRandom`, `ClickerConsistency`, `ClickerCpsLimit`, `ClickerDeviation`, `ClickerDuplicateInterval`, `ClickerFlyingSample`, `ClickerKurtosis`, `ClickerLowDeviation`, `ClickerNegativeInterval`, `ClickerNoRandom`, `ClickerOscillation`, `ClickerPoorRandom`, `ClickerRatioConsistency`, `ClickerRepeatPattern`, `ClickerSqrtFlow`, `ClickerStdConsistency`, `ClickerTickMismatch` |
| Kill aura | 13 | `AttackAcceleration`, `AttackClickDelay`, `AttackEntityAction`, `AttackFrequency`, `AttackLatencyPattern`, `AttackNoSwing`, `AttackPacketLoss`, `AttackPingSkew`, `AttackProtocolOrder`, `HitAccuracy`, `MultiTargetAttack`, `SprintAttackState`, `TargetLockAngle` |
| Auto-block | 10 | `AttackOrderConflict`, `AutoblockTickChange`, `BlockActionOrder`, `BlockInteractWhileUse`, `BlockPlacementOrder`, `DiggingAttack`, `DiggingWhileEntity`, `InteractOrder`, `UseItemAttack`, `UseItemMultiAction` |
| Reach | 5 | `ReachDistance`, `ReachEntity`, `ReachEntityRange`, `ReachMiss`, `ReachRaytrace` |
| Knockback | 6 | `VelocityExplosion`, `VelocityHorizontal`, `VelocityIgnore`, `VelocityJumpReset`, `VelocityMotionDrift`, `VelocitySpoof` |

### Player (127)

| Group | Count | Checks |
|-------|-------|--------|
| Malformed packets | 26 | `PacketActionConflict`, `PacketActionFlood`, `PacketEmptyUseItem`, `PacketEntityExistence`, `PacketEntityTarget`, `PacketInteractSkip`, `PacketInteractSpoof`, `PacketInventoryOrder`, `PacketJumpBoost`, `PacketKeepAliveEcho`, `PacketOffhandSkip`, `PacketOrder`, `PacketRotationRatio`, `PacketSelfInteract`, `PacketSneakState`, `PacketSprintAction`, `PacketTabComplete`, `PacketTransactionBlink`, `PacketTransactionOrder`, `PacketUseItemRotation`, `PacketVerticalDrift`, `PacketWindowOrder`, `SlotChangePacket`, `SlotDuplicate`, `SlotFastSwitch`, `SlotRangeSwitch` |
| Interaction / multi-action | 13 | `AirPlacement`, `InteractDigAction`, `InteractRate`, `MultiActionAttackDrop`, `MultiActionAttackInteract`, `MultiActionAttackSwitch`, `MultiActionAttackUse`, `MultiActionMultiAttack`, `MultiActionUsePlace`, `PlaceSpeed`, `TotemSwapLimit`, `TotemSwapOrder`, `TotemSwapPattern` |
| Break / place | 12 | `BreakAbort`, `BreakActionOrder`, `BreakDelay`, `BreakFaceOrder`, `BreakFluid`, `BreakInstant`, `BreakMulti`, `BreakNoSwing`, `BreakNuker`, `BreakReach`, `BreakSpeed`, `BreakTarget` |
| Inventory | 14 | `InventoryAttack`, `InventoryChestSteal`, `InventoryClickAction`, `InventoryClickButton`, `InventoryClickRate`, `InventoryDig`, `InventoryHeadMove`, `InventoryHeldSlot`, `InventoryJump`, `InventoryMove`, `InventoryMoveClick`, `InventoryPlace`, `InventorySlotAction`, `InventoryUnopened` |
| Crash | 13 | `CrashBook`, `CrashBundle`, `CrashClientSettings`, `CrashCreative`, `CrashLocation`, `CrashNaN`, `CrashPacketSize`, `CrashPayload`, `CrashSequence`, `CrashSign`, `CrashSlot`, `CrashTabComplete`, `CrashWindowClick` |
| Scaffold | 12 | `AnchorCharge`, `ScaffoldAnalysis`, `ScaffoldCursor`, `ScaffoldDirection`, `ScaffoldExpand`, `ScaffoldHitVector`, `ScaffoldMultiPlace`, `ScaffoldPitch`, `ScaffoldPlacement`, `ScaffoldRaytrace`, `ScaffoldReach`, `ScaffoldRotation` |
| Impossible behaviour | 12 | `ImpossibleAbilities`, `ImpossibleDigFace`, `ImpossibleGcd`, `ImpossibleInteract`, `ImpossibleMotion`, `ImpossibleMoveId`, `ImpossiblePitch`, `ImpossibleSlot`, `ImpossibleSpectate`, `ImpossibleText`, `ImpossibleUseItem`, `ImpossibleVehicle` |
| Exploit | 7 | `ExploitAnvilName`, `ExploitBookEdit`, `ExploitChatBypass`, `ExploitDupeReset`, `ExploitLog4j`, `ExploitPaperDupe`, `ExploitTabComplete` |
| Timer | 6 | `TimerAverage`, `TimerBalance`, `TimerExploit`, `TimerNegative`, `TimerSlowdown`, `TimerVehicle` |
| Ping spoof | 6 | `PingDelta`, `PingDiff`, `PingKeepAliveDuplicate`, `PingKeepAliveId`, `PingKeepAliveMagic`, `PingMagicValue` |
| Pathfinding | 4 | `BaritonePitchPredict`, `BaritoneRotationDelta`, `BaritoneRotationDivisor`, `BaritoneSmallRotation` |
| Blink sync | 1 | `BlinkSync` |
| X-ray | 1 | `XRayHeuristic` |

### Misc (6)

| Group | Count | Checks |
|-------|-------|--------|
| Chat | 3 | `ChatFrequency`, `ChatLength`, `CommandFrequency` |
| Spam | 2 | `ClientMessageSpam`, `MessageRepetition` |
| Client | 1 | `ClientPayload` |

## Configuration

Everything generates under `plugins/Yuki/`:

| File | Description |
|------|-------------|
| `settings.yml` | Main config (language, output, feature flags, mitigations, and so on) |
| `check.yml` | Check parameters |
| `punishments.yml` | Punishments |
| `messages.yml` | Message text |
| `database.yml` | Database connection |
| `models/rotation-model.json` | Logistic-regression weights for the rotation checks. Loaded from disk, so edit it and run `/yuki reload` |

### Database

```yaml
# database.yml
data-type: sqlite  # sqlite | mysql | h2 | mongodb
```

SQLite is the default and works out of the box. MySQL and MariaDB want host, port, database, username and password; H2 is embedded; MongoDB is document storage.

### Feature flags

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

Reload after editing, or flip them in game with `/yuki features`.

## Optional hooks

| Plugin | What it's for |
|--------|---------------|
| ViaVersion / ViaBackwards / ViaRewind | Multi-version protocol support |
| PlaceholderAPI | Placeholder substitution |
| MythicMobs | Mob compatibility |
| MyPet | Pet compatibility |

## Building

```bash
git clone https://github.com/Aeth520/Yuki.git
cd Yuki
./gradlew build
```

The jar lands in `build/libs/Yuki-<version>.jar`.

Only the SQLite driver is bundled by default. To include others, pass them at build time:

```bash
./gradlew build -PdbDrivers=mysql,mongodb
```

## How it's built

Java 17 and Gradle, with Shadow for packaging. The main dependencies are PacketEvents 2.15.1 (packet listening), Kyori Adventure (text components), ORMLite (ORM) and HikariCP (connection pooling), plus Manifold and Lombok to cut down on boilerplate.

The bootstrap layer is a container, a composition root, a facade and an ordered phase table: `ServiceRegistry` holds the service instances, `RootService` starts and stops them by phase, `PluginLoader` just delegates, and the phase order lives in `StartupSequence`. The design write-up is in [docs/重写说明.md](./docs/重写说明.md), with the layering details in [docs/wiki/02-lifecycle-bootstrap.md](./docs/wiki/02-lifecycle-bootstrap.md).

## Credits

The projects Yuki references or builds on are listed below; following upstream is worthwhile for new detections and compatibility fixes:

- [PacketEvents](https://github.com/retrooper/packetevents) — the packet event framework
- [GrimAC](https://github.com/GrimAnticheat/Grim) — the prediction engine this one is built on, GPL-3.0 upstream
- [Intave](https://github.com/intave/Intave) — a reference for detection ideas. Its source is publicly readable, but it is licensed under [PolyForm Perimeter 1.0.0](https://polyformproject.org/licenses/perimeter/1.0.0), a non-open-source licence that restricts redistribution and embedding in other products; it is not a regular open-source dependency

## License

Released under the GNU General Public License v3.0; the full text is in [LICENSE](./LICENSE).

The prediction engine is derived from [GrimAC](https://github.com/GrimAnticheat/Grim). As GPL-3.0 requires, that derived portion is licensed under GPL-3.0 as well, and this repository is its source.

## Links

- [GitHub Repository](https://github.com/Aeth520/Yuki)
- [Issue Tracker](https://github.com/Aeth520/Yuki/issues)
