<div align="center">

# Yuki

一款基于 PacketEvents 的 Minecraft 反作弊插件

[English](./README_EN.md) | 简体中文

</div>

## 这是什么

Yuki 是一个跑在服务端的反作弊插件，核心是一套移动预测引擎。

做法不复杂：照着客户端的算法，把玩家的移动、物理、流体、载具重新算一遍，再拿算出来的位置和玩家实际上报的位置逐 tick 对比。对得上就放行，对不上就往下查。

之所以不用单纯的阈值判断，是因为阈值这东西两头都不讨好。正常玩家卡顿一下、被击退一下，速度就可能短暂超标；反过来，作弊器只要把速度压在阈值以下，就能一直跑下去。预测引擎比的是「这个位置在物理上到底可不可能」，误判少一些，告警也更容易解释：哪一 tick、差了多少、差在哪个轴，都拿得出数。

移动之外还有战斗、玩家行为、杂项几类检测，源码里一共声明了 248 项；其中默认配置下真正参与判定的有 128 项，原因见下文「检查一览」。

## 主要功能

- 移动预测引擎，覆盖行走、疾跑、跳跃、鞘翅、载具、流体等场景
- 248 项检查（默认启用 128 项），分移动、战斗、玩家、杂项四个域
- 支持 1.8 到最新版服务端（内置 PacketEvents 2.15.1，覆盖 1.8.8 ~ 26.4），兼容 ViaVersion 系列协议转换
- 内置中英文语言包
- 存储层支持 SQLite、MySQL、H2、MongoDB，也可以通过 `BackendRegistry` 接自己的后端
- API 层做了平台抽象（`api/AntiCheatUser`、`api/PlayerAPI` 和一组 `api/events` 事件），以后要扩到 Velocity 这类代理端，检测逻辑不用重写
- 检查可以运行时开关，不用重启
- 违规告警能推送到 Discord
- 可以导出运行状态 JSON，排障时比翻日志快
- 带 TPS、MSPT 和单条检查耗时统计

## 环境要求

| 依赖 | 版本 |
|------|------|
| Java | 17+ |
| Minecraft | 1.8 ~ 最新版本 |
| 服务端 | Paper / Spigot（推荐 Paper） |
| PacketEvents | 内置（2.15.1） |

Yuki 本身用 Java 17 编译，所以跑服务端的 JVM 至少得是 17。

这会和一部分老服务端冲突：1.17 以下的官方版本只支持到 Java 16。实测 PandaSpigot 1.8.8 和 Spigot 1.9.4 用 Java 17 起得来；但 Paper 1.16.5 及更早的版本在启动器里写死了 Java 版本检查，会直接报 `Only up to Java 16 is supported`，这类端只能换 Spigot。另外 1.20.5+ 要 Java 21+，26.1+ 要 Java 25+，这是服务端自己的要求，和 Yuki 没关系。

实测能正常启动的：PandaSpigot 1.8.8、Spigot 1.9.4、Paper 1.12.2、Paper 1.17.1、Paper 1.20.4、Paper 1.20.6、Paper 1.21.7、Paper 1.21.11、Paper 26.3、Paper 26.4.1，启动日志里没有异常。

### 启动参数（可选）

向量运算在条件允许时会走 JDK 的 SIMD 孵化模块。不加参数也能跑，只是会回退到标量实现，功能一样，稍慢一点：

```
--add-modules jdk.incubator.vector
```

丢进启动脚本的 JVM 参数里就行：

```bat
java -Xms4G -Xmx4G --add-modules jdk.incubator.vector -jar paper.jar nogui
```

这个模块从 JDK 16 开始提供，属于孵化模块，启动时打一行 incubator 警告是正常的。

### 平台差异

Paper 系（Paper、Purpur 这些分支）会挂上 TickEndEvent，计时更准一些；Spigot、CraftBukkit 系没有这个事件，退化成按 tick 边界处理，功能不受影响。

插件按 Bukkit 的单主线程模型写的，别在区域化多线程调度的服务端上跑。

## 安装

1. 从 [Releases](https://github.com/Aeth520/Yuki/releases) 下载最新的 `Yuki-<version>.jar`
2. 放进服务器的 `plugins/` 目录
3. 启动服务器，插件会自动生成配置文件
4. 按需改 `plugins/Yuki/` 下的配置

## 命令

主命令 `/yuki`，别名 `/yk`。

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
| `yuki.staff` | 员工命令权限（不包含 `yuki.exempt.setback`） | op |
| `yuki.commands` | 基础命令权限 | op |
| `yuki.exempt` | 豁免所有检查 | op |
| `yuki.exempt.cancel` | 豁免事件取消 | op |
| `yuki.exempt.setback` | 豁免回弹 | false |
| `yuki.exempt.highpingkick` | 豁免高延迟踢出 | op |
| `yuki.antiplugin` | 插件列表伪装 | op |
| `yuki.brand` | 查看客户端品牌 | op |

## 检查一览

下面按域和子域列出全部 248 项。表里的名字就是 `@CheckData(name=...)`，也是配置文件里的键名和 `punishments` 中 `checks:` 的匹配名。除了 `PacketOrder`（对应类 `PacketPostOrder`），其余都和类名一致。

**装上不等于全在跑。** 这 248 项里有 100 项标记了 `experimental = true`；其余 148 项里又有 20 项没有被 `punishments.yml` 的任何惩罚组引用。两项条件互相独立：未被惩罚组引用的检查（共 32 项，其中 12 项同时也是实验性检查）需要先被惩罚组引用；实验性检查还要求 `function.experimental: true`，或者更推荐地，把检查名单独写进 `function.experimental-checks: ["RotationModelInference"]`（精确匹配、不区分大小写，仍须被惩罚组引用）。两项都满足才会真正参与判定，所以默认配置下实际启用的是 **128 项**。完整名单和逐项触发方式见 [docs/云服务器实测清单.md](./docs/云服务器实测清单.md)；首轮按优先级排列的实测步骤与反馈格式见 [docs/首轮实测清单.md](./docs/首轮实测清单.md)。

26.12 新加入的移动预测检查 `Phase` 还没有经过真实客户端与服务端版本的实测，已标为 experimental、默认关闭；验证时用 `function.experimental-checks: ["Phase"]` 单项放行。

### 移动 31 项

| 分组 | 数量 | 检查 |
|------|------|------|
| 鞘翅 | 11 | `ElytraFlying`、`ElytraFrequency`、`ElytraGlideState`、`ElytraGround`、`ElytraLevitation`、`ElytraMotionChange`、`ElytraNoItem`、`ElytraNoJump`、`ElytraPitchDown`、`ElytraVehicle`、`ElytraWater` |
| 无减速 | 7 | `NoSlowBlindness`、`NoSlowBlocking`、`NoSlowExploit`、`NoSlowSneak`、`NoSlowSneakWalk`、`NoSlowUseItem`、`NoSlowWeb` |
| 疾跑 | 4 | `SprintBlindness`、`SprintGliding`、`SprintWall`、`SprintWater` |
| 载具 | 4 | `VehicleFlyDrift`、`VehicleFlyMotion`、`VehicleNoSaddle`、`VehicleSaddleState` |
| 地面 | 3 | `GroundMath`、`GroundNoFall`、`GroundStats` |
| 移动验证 | 2 | `MovementValidation`、`Phase` |

### 战斗 84 项

| 分组 | 数量 | 检查 |
|------|------|------|
| 旋转/瞄准 | 31 | `RotationAngleStall`、`RotationAxisDeviation`、`RotationConsistencyScore`、`RotationDerivativeFlow`、`RotationDivisorRows`、`RotationDualDeviation`、`RotationEntropyDrift`、`RotationEntropySpike`、`RotationFarSnap`、`RotationGcdCollapse`、`RotationGcdRatio`、`RotationGcdShift`、`RotationIntegerRepeat`、`RotationJerkProfile`、`RotationModelInference`、`RotationModuleFusion`、`RotationModuloResidue`、`RotationMouseDelta`、`RotationOutlierDensity`、`RotationOutlierRank`、`RotationPathDeviation`、`RotationPitchAccel`、`RotationPitchFlat`、`RotationSensitivityGrid`、`RotationSnapLock`、`RotationStrategyChain`、`RotationThresholdRatio`、`RotationVariancePolarity`、`RotationYawAccel`、`RotationYawOnly`、`RotationYawPitchRatio` |
| 自动点击 | 19 | `ClickerAverageInterval`、`ClickerAverageSpread`、`ClickerBadRandom`、`ClickerConsistency`、`ClickerCpsLimit`、`ClickerDeviation`、`ClickerDuplicateInterval`、`ClickerFlyingSample`、`ClickerKurtosis`、`ClickerLowDeviation`、`ClickerNegativeInterval`、`ClickerNoRandom`、`ClickerOscillation`、`ClickerPoorRandom`、`ClickerRatioConsistency`、`ClickerRepeatPattern`、`ClickerSqrtFlow`、`ClickerStdConsistency`、`ClickerTickMismatch` |
| 杀戮光环 | 13 | `AttackAcceleration`、`AttackClickDelay`、`AttackEntityAction`、`AttackFrequency`、`AttackLatencyPattern`、`AttackNoSwing`、`AttackPacketLoss`、`AttackPingSkew`、`AttackProtocolOrder`、`HitAccuracy`、`MultiTargetAttack`、`SprintAttackState`、`TargetLockAngle` |
| 自动格挡 | 10 | `AttackOrderConflict`、`AutoblockTickChange`、`BlockActionOrder`、`BlockInteractWhileUse`、`BlockPlacementOrder`、`DiggingAttack`、`DiggingWhileEntity`、`InteractOrder`、`UseItemAttack`、`UseItemMultiAction` |
| 攻击距离 | 5 | `ReachDistance`、`ReachEntity`、`ReachEntityRange`、`ReachMiss`、`ReachRaytrace` |
| 击退 | 6 | `VelocityExplosion`、`VelocityHorizontal`、`VelocityIgnore`、`VelocityJumpReset`、`VelocityMotionDrift`、`VelocitySpoof` |

### 玩家 127 项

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
| 计时器 | 6 | `TimerAverage`、`TimerBalance`、`TimerExploit`、`TimerNegative`、`TimerSlowdown`、`TimerVehicle` |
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

## 配置

配置都生成在 `plugins/Yuki/` 下：

| 文件 | 说明 |
|------|------|
| `settings.yml` | 主配置（语言、输出、功能开关、缓解措施等） |
| `check.yml` | 检查参数 |
| `punishments.yml` | 惩罚配置 |
| `messages.yml` | 消息文本 |
| `database.yml` | 数据库配置 |
| `models/rotation-model.json` | 旋转检测的逻辑回归模型权重，外部加载，改完 `/yuki reload` 生效 |

### 数据库

```yaml
# database.yml
data-type: sqlite  # sqlite | mysql | h2 | mongodb
```

SQLite 是默认值，开箱即用。MySQL / MariaDB 需要填 host、port、database、username、password；H2 是嵌入式；MongoDB 走文档存储。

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

改完重载即可，也可以直接用 `/yuki features` 在游戏里切。

## 可选 Hook

| 插件 | 用途 |
|------|------|
| ViaVersion / ViaBackwards / ViaRewind | 多版本协议支持 |
| PlaceholderAPI | 变量替换 |
| MythicMobs | 怪物兼容 |
| MyPet | 宠物兼容 |

## 构建

```bash
git clone https://github.com/Aeth520/Yuki.git
cd Yuki
./gradlew build
```

产物在 `build/libs/Yuki-<version>.jar`。

默认只打包 SQLite 驱动。要用别的数据库，构建时带上参数：

```bash
./gradlew build -PdbDrivers=mysql,mongodb
```

## 技术架构

Java 17 加 Gradle，打包用 Shadow。主要依赖是 PacketEvents 2.15.1（数据包监听）、Kyori Adventure（文本组件）、ORMLite（ORM）、HikariCP（连接池），另外用了 Manifold 和 Lombok 减少样板代码。

启动层是「容器 + 组装根 + 门面 + 有序阶段表」：`ServiceRegistry` 管服务实例，`RootService` 按阶段表启停，`PluginLoader` 只做委托，阶段顺序写在 `StartupSequence` 里。设计说明见 [docs/重写说明.md](./docs/重写说明.md)，分层的细节在 [docs/wiki/02-lifecycle-bootstrap.md](./docs/wiki/02-lifecycle-bootstrap.md)。

## 致谢

以下是 Yuki 参考或建立在之上的项目，建议一并关注上游的检测与兼容性修复：

- [PacketEvents](https://github.com/retrooper/packetevents)：数据包事件框架
- [GrimAC](https://github.com/GrimAnticheat/Grim)：预测引擎的基础架构，GPL-3.0 上游
- [Intave](https://github.com/intave/Intave)：检测思路参考。源码公开可读，但采用 [PolyForm Perimeter 1.0.0](https://polyformproject.org/licenses/perimeter/1.0.0) 许可证（非开源许可证，限制再分发和并入其他产品），不是可以按开源依赖方式合并的代码

## 许可证

本项目以 GNU General Public License v3.0 发布，全文见 [LICENSE](./LICENSE)。

预测引擎部分衍生自 [GrimAC](https://github.com/GrimAnticheat/Grim)，按 GPL-3.0 的要求，这部分衍生代码同样以 GPL-3.0 授权，对应源码就是这个仓库。

## 链接

- [GitHub 仓库](https://github.com/Aeth520/Yuki)
- [问题反馈](https://github.com/Aeth520/Yuki/issues)
