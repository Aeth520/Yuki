<div align="center">

# Yuki

**一款基于 PacketEvents 的高性能 Minecraft 反作弊插件**

[English](./README_EN.md) | 简体中文

</div>

## 简介

Yuki 是一款面向 Minecraft 服务端的反作弊插件，采用预测引擎架构：通过完整复现客户端的移动、物理与流体计算，把玩家上报的位置与理论位置逐 tick 比对，从而精确识别各类作弊行为。设计目标是低误判、可解释、可运维——每一条检测都有独立的阈值、豁免与回放记录。

## 特性

- **预测引擎**：完整模拟客户端移动、物理、流体、载具等行为
- **丰富检查**：覆盖移动、战斗、玩家、搭建、聊天、MultiActions 等六大类共 200+ 项检查
- **多版本支持**：支持 1.8 - 最新版本服务端（内置 PacketEvents 2.14.0，覆盖 1.8.8 ~ 26.3），兼容 ViaVersion 协议转换
- **多语言**：内置中文和英文两种语言包
- **平台抽象**：平台无关的 API 层（AntiCheatUser、EventBus），便于扩展到 Velocity 等代理端
- **存储抽象**：支持 SQLite、MySQL、H2、MongoDB，可通过 BackendRegistry 注册自定义后端
- **Feature Flags**：运行时动态开关各类检查和功能
- **Discord Webhook**：违规警报推送至 Discord
- **诊断 Dump**：导出插件运行状态为 JSON，便于排障
- **性能监控**：实时 TPS、MSPT、检查耗时统计

## 环境要求

| 依赖 | 版本 |
|------|------|
| Java | 17+ |
| Minecraft | 1.8 ~ 最新版本 |
| 服务端 | Paper / Spigot（推荐 Paper） |
| PacketEvents | 内置（2.14.0） |

> **关于 Java 版本**：Yuki 自身以 Java 17 编译，因此**运行服务端的 JVM 必须是 Java 17 或更高**。
> 1.17 以下的老服务端官方只支持到 Java 16，实测 **Spigot / PandaSpigot 1.8.8、Spigot 1.9.4 用 Java 17 启动可以正常运行**；
> 但 Paper 1.16.5 及更早版本带有启动器的硬性 Java 版本检查（`Only up to Java 16 is supported`），这类服务端请改用对应的 Spigot 端。
> 1.20.5+ 需 Java 21+，26.1+ 需 Java 25+（这是服务端本身的要求，与 Yuki 无关）。

**已实测启动通过的服务端**：PandaSpigot 1.8.8、Spigot 1.9.4、Paper 1.12.2、Paper 1.17.1、Paper 1.20.4、Paper 1.20.6、Paper 1.21.7、Paper 1.21.11、Paper 26.3（均无异常日志）。

### 性能与启动参数（可选）

Yuki 的向量运算在可用时会走 JDK 的 SIMD 孵化模块加速。**不加下面这个参数也能正常运行**（会自动回退到标量实现，功能完全一致，只是略慢）：

```
--add-modules jdk.incubator.vector
```

加在服务端启动脚本的 JVM 参数里即可，例如：

```bat
java -Xms4G -Xmx4G --add-modules jdk.incubator.vector -jar paper.jar nogui
```

该模块从 JDK 16 起可用，属于孵化模块，启动时会打印一条 incubator 警告，属正常现象。

### 平台支持说明

- **Paper 系**（Paper / Purpur 等分支）：完整支持，会启用 TickEndEvent 以获得更精确的计时。
- **Spigot / CraftBukkit 系**：完整支持，退化为按 tick 边界处理。

本插件基于单一主线程的 Bukkit 调度模型实现，请勿在采用区域化多线程调度的服务端上运行。

## 安装

1. 从 [Releases](https://github.com/Aeth520/Yuki/releases) 下载最新 `Yuki-<version>.jar`
2. 将 jar 文件放入服务器的 `plugins/` 目录
3. 启动服务器，插件会自动生成配置文件
4. 根据需要修改 `plugins/Yuki/` 下的配置文件

## 命令

主命令：`/yuki`（别名 `/yk`）

| 子命令 | 说明 | 权限 |
|--------|------|------|
| `help` | 查看帮助 | `yuki.commands` |
| `reload` | 重载配置 | `yuki.commands` |
| `alerts` | 切换警报显示 | `yuki.commands.alert` |
| `spectate` / `spec` | 旁观玩家 | `yuki.commands.spectate` |
| `stopspectate` / `stopspec` | 停止旁观 | `yuki.commands.stopspectating` |
| `freeze` | 冻结玩家 | `yuki.commands.freeze` |
| `unfreeze` | 解冻玩家 | `yuki.commands.freeze` |
| `setback` | 强制回弹玩家 | `yuki.commands.setback` |
| `mitigate` | 缓解措施管理 | `yuki.commands.mitigate` |
| `verbose` | 详细信息切换 | `yuki.commands` |
| `perf` / `benchmark` | 性能监控统计 | `yuki.commands` |
| `debug` | 调试模式 | `yuki.commands` |
| `profile` | 玩家档案 | `yuki.commands` |
| `log` / `logs` | 违规日志查询 | `yuki.commands` |
| `history` / `hist` | 历史记录 | `yuki.commands` |
| `dump` | 导出诊断 Dump | `yuki.commands.dump` |
| `features` | 功能开关管理 | `yuki.commands.features` |
| `discordtest` | 测试 Discord Webhook | `yuki.commands` |
| `crash` | 崩溃玩家客户端 | `yuki.commands` |
| `decrypt` | 解密操作 | `yuki.commands.decrypt` |

## 权限

| 权限节点 | 说明 | 默认 |
|----------|------|------|
| `yuki.staff` | 员工权限（包含下列所有子权限） | op |
| `yuki.commands` | 基础命令权限 | op |
| `yuki.exempt` | 豁免所有检查 | op |
| `yuki.exempt.cancel` | 豁免事件取消 | op |
| `yuki.exempt.setback` | 豁免回弹 | op |
| `yuki.exempt.highpingkick` | 豁免高延迟踢出 | op |
| `yuki.antiplugin` | 插件列表伪装 | op |
| `yuki.brand` | 查看客户端品牌 | op |

## 检查类别

共 **249** 个检查，按检测域与子域分组。括号里是类名，也就是 `@CheckData(name=...)`、配置文件键名与 `punishments` 里 `checks:` 的匹配名。

### 移动 30 项

| 分组 | 数量 | 检查 |
|------|------|------|
| 鞘翅 | 11 | `ElytraFlying`、`ElytraFrequency`、`ElytraGlideState`、`ElytraGround`、`ElytraLevitation`、`ElytraMotionChange`、`ElytraNoItem`、`ElytraNoJump`、`ElytraPitchDown`、`ElytraVehicle`、`ElytraWater` |
| 无减速 | 7 | `NoSlowBlindness`、`NoSlowBlocking`、`NoSlowExploit`、`NoSlowSneak`、`NoSlowSneakWalk`、`NoSlowUseItem`、`NoSlowWeb` |
| 疾跑 | 4 | `SprintBlindness`、`SprintGliding`、`SprintWall`、`SprintWater` |
| 载具 | 4 | `VehicleFlyDrift`、`VehicleFlyMotion`、`VehicleNoSaddle`、`VehicleSaddleState` |
| 地面 | 3 | `GroundMath`、`GroundNoFall`、`GroundStats` |
| 移动验证 | 1 | `MovementValidation` |

### 战斗 84 项

| 分组 | 数量 | 检查 |
|------|------|------|
| 旋转/瞄准 | 31 | `RotationAngleStall`、`RotationAxisDeviation`、`RotationConsistencyScore`、`RotationDerivativeFlow`、`RotationDivisorRows`、`RotationDualDeviation`、`RotationEntropyDrift`、`RotationEntropySpike`、`RotationFarSnap`、`RotationGcdCollapse`、`RotationGcdRatio`、`RotationGcdShift`、`RotationIntegerRepeat`、`RotationJerkProfile`、`RotationModelInference`、`RotationModuleFusion`、`RotationModuloResidue`、`RotationMouseDelta`、`RotationOutlierDensity`、`RotationOutlierRank`、`RotationPathDeviation`、`RotationPitchAccel`、`RotationPitchFlat`、`RotationSensitivityGrid`、`RotationSnapLock`、`RotationStrategyChain`、`RotationThresholdRatio`、`RotationVariancePolarity`、`RotationYawAccel`、`RotationYawOnly`、`RotationYawPitchRatio` |
| 自动点击 | 19 | `ClickerAverageInterval`、`ClickerAverageSpread`、`ClickerBadRandom`、`ClickerConsistency`、`ClickerCpsLimit`、`ClickerDeviation`、`ClickerDuplicateInterval`、`ClickerFlyingSample`、`ClickerKurtosis`、`ClickerLowDeviation`、`ClickerNegativeInterval`、`ClickerNoRandom`、`ClickerOscillation`、`ClickerPoorRandom`、`ClickerRatioConsistency`、`ClickerRepeatPattern`、`ClickerSqrtFlow`、`ClickerStdConsistency`、`ClickerTickMismatch` |
| 杀戮光环 | 13 | `AttackAcceleration`、`AttackClickDelay`、`AttackEntityAction`、`AttackFrequency`、`AttackLatencyPattern`、`AttackNoSwing`、`AttackPacketLoss`、`AttackPingSkew`、`AttackProtocolOrder`、`HitAccuracy`、`MultiTargetAttack`、`SprintAttackState`、`TargetLockAngle` |
| 自动格挡 | 10 | `AttackOrderConflict`、`AutoblockTickChange`、`BlockActionOrder`、`BlockInteractWhileUse`、`BlockPlacementOrder`、`DiggingAttack`、`DiggingWhileEntity`、`InteractOrder`、`UseItemAttack`、`UseItemMultiAction` |
| 攻击距离 | 5 | `ReachDistance`、`ReachEntity`、`ReachEntityRange`、`ReachMiss`、`ReachRaytrace` |
| 击退 | 6 | `VelocityExplosion`、`VelocityHorizontal`、`VelocityIgnore`、`VelocityJumpReset`、`VelocityMotionDrift`、`VelocitySpoof` |

### 玩家 128 项

| 分组 | 数量 | 检查 |
|------|------|------|
| 异常数据包 | 26 | `PacketActionConflict`、`PacketActionFlood`、`PacketEmptyUseItem`、`PacketEntityExistence`、`PacketEntityTarget`、`PacketInteractSkip`、`PacketInteractSpoof`、`PacketInventoryOrder`、`PacketJumpBoost`、`PacketKeepAliveEcho`、`PacketOffhandSkip`、`PacketOrder`、`PacketRotationRatio`、`PacketSelfInteract`、`PacketSneakState`、`PacketSprintAction`、`PacketTabComplete`、`PacketTransactionBlink`、`PacketTransactionOrder`、`PacketUseItemRotation`、`PacketVerticalDrift`、`PacketWindowOrder`、`SlotChangePacket`、`SlotDuplicate`、`SlotFastSwitch`、`SlotRangeSwitch` |
| 交互/多动作 | 13 | `AirPlacement`、`InteractDigAction`、`InteractRate`、`MultiActionAttackDrop`、`MultiActionAttackInteract`、`MultiActionAttackSwitch`、`MultiActionAttackUse`、`MultiActionMultiAttack`、`MultiActionUsePlace`、`PlaceSpeed`、`TotemSwapLimit`、`TotemSwapOrder`、`TotemSwapPattern` |
| 破坏/放置 | 12 | `BreakAbort`、`BreakActionOrder`、`BreakDelay`、`BreakFaceOrder`、`BreakFluid`、`BreakInstant`、`BreakMulti`、`BreakNoSwing`、`BreakNuker`、`BreakReach`、`BreakSpeed`、`BreakTarget` |
| 背包 | 14 | `InventoryAttack`、`InventoryChestSteal`、`InventoryClickAction`、`InventoryClickButton`、`InventoryClickRate`、`InventoryDig`、`InventoryHeadMove`、`InventoryHeldSlot`、`InventoryJump`、`InventoryMove`、`InventoryMoveClick`、`InventoryPlace`、`InventorySlotAction`、`InventoryUnopened` |
| 崩溃 | 13 | `CrashBook`、`CrashBundle`、`CrashClientSettings`、`CrashCreative`、`CrashLocation`、`CrashNaN`、`CrashPacketSize`、`CrashPayload`、`CrashSequence`、`CrashSign`、`CrashSlot`、`CrashTabComplete`、`CrashWindowClick` |
| 自动搭桥 | 12 | `AnchorCharge`、`ScaffoldAnalysis`、`ScaffoldCursor`、`ScaffoldDirection`、`ScaffoldExpand`、`ScaffoldHitVector`、`ScaffoldMultiPlace`、`ScaffoldPitch`、`ScaffoldPlacement`、`ScaffoldRaytrace`、`ScaffoldReach`、`ScaffoldRotation` |
| 不可能行为 | 12 | `ImpossibleAbilities`、`ImpossibleDigFace`、`ImpossibleGcd`、`ImpossibleInteract`、`ImpossibleMotion`、`ImpossibleMoveId`、`ImpossiblePitch`、`ImpossibleSlot`、`ImpossibleSpectate`、`ImpossibleText`、`ImpossibleUseItem`、`ImpossibleVehicle` |
| 漏洞利用 | 7 | `ExploitAnvilName`、`ExploitBookEdit`、`ExploitChatBypass`、`ExploitDupeReset`、`ExploitLog4j`、`ExploitPaperDupe`、`ExploitTabComplete` |
| 计时器 | 7 | `TimerAverage`、`TimerBalance`、`TimerExploit`、`TimerMitigation`、`TimerNegative`、`TimerSlowdown`、`TimerVehicle` |
| 延迟欺骗 | 6 | `PingDelta`、`PingDiff`、`PingKeepAliveDuplicate`、`PingKeepAliveId`、`PingKeepAliveMagic`、`PingMagicValue` |
| 路径寻找 | 4 | `BaritonePitchPredict`、`BaritoneRotationDelta`、`BaritoneRotationDivisor`、`BaritoneSmallRotation` |
| 瞬移同步 | 1 | `BlinkSync` |
| 透视 | 1 | `XRayHeuristic` |

### 杂项 6 项

| 分组 | 数量 | 检查 |
|------|------|------|
| 聊天 | 3 | `ChatFrequency`、`ChatLength`、`CommandFrequency` |
| 刷屏 | 2 | `ClientMessageSpam`、`MessageRepetition` |
| 客户端 | 1 | `ClientPayload` |

### 基岩版 1 项

| 分组 | 数量 | 检查 |
|------|------|------|
| 基岩版飞行 | 1 | `BedrockFly` |

## 配置

配置文件位于 `plugins/Yuki/` 目录下：

| 文件 | 说明 |
|------|------|
| `settings.yml` | 主配置（语言、输出、功能开关、缓解措施等） |
| `check.yml` | 检查参数配置 |
| `punishments.yml` | 惩罚配置 |
| `messages.yml` | 消息文本 |
| `database.yml` | 数据库配置 |
| `models/rotation-model.json` | 旋转检测逻辑回归模型权重（外部加载，可编辑后用 `/yuki reload` 生效） |

### 数据库配置

```yaml
# database.yml
data-type: sqlite  # sqlite | mysql | h2 | mongodb
```

- **SQLite**：默认，无需额外配置
- **MySQL/MariaDB**：配置 host/port/database/username/password
- **H2**：嵌入式数据库
- **MongoDB**：文档型数据库

### 功能开关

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

也可通过 `/yuki features` 命令运行时切换。

## 可选 Hook 插件

| 插件 | 功能 |
|------|------|
| ViaVersion / ViaBackwards / ViaRewind | 多版本协议支持 |
| Geyser-Spigot | 基岩版玩家支持 |
| Floodgate | 基岩版账号管理 |
| PlaceholderAPI | 变量替换 |
| MythicMobs | 怪物兼容 |
| MyPet | 宠物兼容 |

## 构建

```bash
git clone https://github.com/Aeth520/Yuki.git
cd Yuki
./gradlew build
```

构建产物：`build/libs/Yuki-<version>.jar`

### 自定义数据库驱动打包

默认仅打包 SQLite 驱动，如需其他驱动：

```bash
./gradlew build -PdbDrivers=mysql,mongodb
```

## 技术架构

- **Java 17** + **Gradle**（Shadow 插件）
- **PacketEvents 2.14.0**：数据包监听与协议处理
- **Kyori Adventure**：文本组件处理
- **ORMLite**：ORM 映射
- **HikariCP**：连接池
- **Manifold**：编译期处理器
- **Lombok**：代码简化

启动层采用「容器 + 组装根 + 门面 + 有序阶段表」结构（`ServiceRegistry` / `RootService` / `PluginLoader` / `InitManager`），设计说明见 [docs/重写说明.md](./docs/重写说明.md)，分层细节见 [docs/wiki/02-lifecycle-bootstrap.md](./docs/wiki/02-lifecycle-bootstrap.md)。

## 致谢

本项目站在以下开源项目与团队的肩上，它们都在**持续更新**，建议同时关注上游的最新检测与兼容性修复：

- [PacketEvents](https://github.com/retrooper/packetevents) - 数据包事件框架
- [GrimAC](https://github.com/GrimAnticheat/Grim) - 预测引擎基础架构（GPL-3.0 上游，许可证合规声明见下节）
- [Intave](https://github.com/intave/Intave) - 检测理念参考（闭源商业插件，GitHub 仓库仅用于 issue 与文档）

## 许可证

本项目以 **GNU General Public License v3.0** 发布，详见 [LICENSE](./LICENSE)。

> 许可证合规声明：本项目的预测引擎部分衍生自 [GrimAC](https://github.com/GrimAnticheat/Grim)（GPL-3.0）。按 GPL-3.0 要求，该部分衍生代码同样以 GPL-3.0 授权，完整许可证文本见 [LICENSE](./LICENSE)，对应源码即本仓库。

## 链接

- [GitHub 仓库](https://github.com/Aeth520/Yuki)
- [问题反馈](https://github.com/Aeth520/Yuki/issues)
