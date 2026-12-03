# 更新日志

本文件记录 Yuki 的重要变更。格式参考 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)，
版本号采用 `年.月.构建号`（例如 `26.12.1`）。

## [26.12.4] - 2026-12-03

### 新增
- **SprintB (Wall)**：撞墙时仍在冲刺。判定 `wasHardHorizontalCollision && !startedSprintingThisTick
  && !isNearGlitchyBlock && !inVehicle() && !lastVehicleSwitch.hasOccurredSince(0)
  && (!wasTouchingWater || clientVersion < 1.13) && wasLastPredictionCompleteChecked`，
  冲刺则 setback，否则 reward。移植自 GrimAC `SprintE`。
- **SprintC (Gliding)**：滑翔时仍在冲刺。仅 1.21.4+ 生效（该版本起客户端才会在滑翔时保留
  冲刺状态），`wasGliding && isGliding` 时冲刺即 flag。移植自 GrimAC `SprintF`。
- `checks/` 与 `punishments/` 增加 `SprintB`、`SprintC` 两个 punish group（`SprintA` 此前
  未在 `punishments.yml` 中登记，实际从未启用，本次一并补上）。

### 修复
- **高延迟下 SprintA 误判**：`PacketPlayerRespawn` 把进食后的 `food` 值挂在
  `lastTransactionReceived` 上，应挂在 `lastTransactionSent` 上（移植 GrimAC `4ba5f53d9b`）。
  否则玩家饥饿值下降时，真实时间线与事务线错位，SprintA 会把正常行为判成异常。
- **回弹击退导致的 Post 误判**：`MovementCheckRunner` 在判定是否重置 0.03 不确定性时，
  未排除「插件自己下发的 setback 击退」。新增 `VectorData.isSetbackKb(PlayerData)`
  （1.9–1.21.1 生效），命中时不重置，避免回弹落地前一 tick 误触发 Post
  （移植 GrimAC `7af5d67962`）。
- **pre-via 检查被重复派发**：`CheckManager.onPacketReceive` 同时派发了 `preViaPacketChecks`
  与 `preViaPostPredictionChecks`，而 `onPreViaPacketReceive` 已经派发过同一批检查。
  结果是 `SpamA`、`BadPacketsJ/K/N/Q/I` 每个数据包会被调用两次，`buffer` 翻倍、误判概率上升。
  现从 `onPacketReceive` 中移除这两个桶（pre-via 阶段由独立监听器负责）。

## [26.12.3] - 2026-12-03

### 变更
- **移除全部 Folia 支持残留**。项目从未真正适配 Folia 的区域化调度器（`folia-supported`
  未声明、调度仍走单一主线程的 Bukkit 调度器），保留的半成品只会让人误以为可用。
  - 删除 `PaperUtils.getTPS(Location, boolean isFolia)` 的 Folia 分支（含 `getRegionTPS`
    反射与 `runTask` 包装），改为单一的 `PaperUtils.getTPS()`，内部走
    `SpigotReflectionUtil.getTPS()`，Paper 与 Spigot 通用。
  - 删除 `ConfigManager.hookFoliaTPS` 字段与 `hooks.luminol` 配置读取（该字段此前无任何读取点，
    属死配置）；同步删除 `settings/zh.yml`、`settings/en.yml` 中的 `hooks.luminol` 项。
  - 删除 `/yuki info` 的 `%folia%` 占位符与 `messages/{zh,en}.yml` 中对应的
    `是否是Folia` / `Is Folia` 行（该值此前硬编码为 `false`）。
  - 服务端类型检测日志不再列出 Luminol。
- 文档同步：README / README_EN 平台支持说明改为「Paper 系 / Spigot 系完整支持」并注明
  「请勿在采用区域化多线程调度的服务端上运行」；`docs/wiki` 中 `hookFoliaTPS`、
  `hooks.luminol`、`ServerFreezeListener`、`folia-*.jar` 等相关描述一并清理。

## [26.12.2] - 2026-12-01

### 变更
- 仓库整理：新增 GitHub Actions CI（JDK 17 编译 + shadowJar + 产物校验与上传）、`.editorconfig`、
  本更新日志；移除 `build.gradle.kts` 中已失效的 `papermc.io/repo` 仓库（403）与 Mythic 反射化后
  不再需要的 Lumine 仓库；`publishing` 补上实际仓库目标（`build/maven-repo`），此前 `publish` 无目标。
- 删除死代码包：`predictionengine/blockeffects`、`predictionengine/fluid`、`util/bukkit`
  （共 12 个文件，全仓零引用；方块效果实际内联在 `Collisions.onInsideBlock`，流体状态在
  `PlayerBaseTick`）。`docs/wiki` 中对应章节已同步改写。

### 修复
- `Collisions.applyEffectsFromBlocks` 增加按客户端版本分档的遍历熔断，避免极端移动包下
  `checkInsideBlocks` 的方块遍历量失控（对齐 Grim `BlockEffectsResolverV1_21_10` 的 `iterationCount` 上限）。
- 传送旋转按客户端版本归一化（新增 `RotationData.fromServer`），修复 1.21.9+ 服务端传送时
  对 pitch 错误做 `% 360` 归一化导致的朝向判定偏差。

### 文档
- README / README_EN 补充 SIMD 启动参数（`--add-modules jdk.incubator.vector`，不加也可运行）
  与平台支持说明（Paper 系 / Spigot 系完整支持）。

## [26.12.1] - 2026-12-01

### 变更
- 版本号更新至 `26.12.1`（`build.gradle.kts`、`AGENT.md`、`docs/wiki` 同步）。

## [26.8.1] - 2026-11-29

### 新增
- **全面兼容 Minecraft 1.8 ~ 最新版本（26.3）**：
  - 协议层：内置 PacketEvents 由 `2.13.0` 升级到 `2.14.0`，新增 `V_26_3` 支持（此前 26.3 会因
    PacketEvents 主动禁用插件而连带崩溃）；启动时校验服务端版本与 PacketEvents 识别结果是否一致。
  - NMS 层：修复 1.20.5+ 服务端 `getPackageName()` 只有 3 段时 `split("\\.")[3]` 抛
    `ArrayIndexOutOfBoundsException` 的问题；移除所有 `IllegalStateException("unsupported server version")`
    硬失败，改为软降级并打日志；适配 1.21.7+ `LivingEntity#clearActiveItem` 改名为 `stopUsingItem`/`releaseUsingItem`。
  - 1.8–1.12 兼容层：新增 `util/ray/AABB`（版本无关包围盒）、`protocol/nms/BlockStateIds`
    （反射 `BlockData` 与 legacy id 双通道）、重写 `RayTraceUtil`（反射 `rayTraceBlocks` + 体素 DDA 回退）；
    `ListenerInit` 按 `V_1_9` / `V_1_11` / `V_1_13` 精确门控监听器注册。
  - 依赖与构建：MythicMobs 改为反射桥接（`util/hook/MythicMobsReflect`），移除 `Mythic-Dist` 编译依赖，
    兼容 4.x/5.x；SLF4J 由 `compileOnly` 改为 `implementation` + relocate（1.8–1.17 服务端不提供
    `org.slf4j`，此前在 1.9.4 上 Hikari 初始化会 `NoClassDefFoundError`）。
  - 运行时健壮性：`onEnable`/`onDisable` 去掉硬断言，PacketEvents 初始化失败时干净地禁用自身并打印根因。
- 新增 `tools/compatcheck.py`：跨服务端 jar 的 Bukkit API 兼容性扫描工具（按继承链解析成员）。
- 新增 `docs/wiki` 架构文档（16 篇）与 `AGENT.md` 开发约定。

### 移除
- 删除检查：`AutoBlockE`、`ChatD`、`AutoClickerR`、`AutoTotemD`、`BadPacketsY`、`MultiActionsG`、
  `ChiSquare`、`Gamma`（均已无引用）。
- 从版本库移除第三方反作弊参考产物 `anticheat/`（约 106MB 的 jar 与反编译源码，第三方许可证），
  构建不依赖该目录。

### 已实测启动通过
PandaSpigot 1.8.8、Spigot 1.9.4、Paper 1.12.2、Paper 1.17.1、Paper 1.20.4、Paper 1.20.6、
Paper 1.21.7、Paper 1.21.11、Paper 26.3。

## 更早的版本

`26.8.1` 之前的提交历史见 `git log`。本项目基于 [GrimAC](https://github.com/GrimAnticheat/Grim)
（GPL-3.0）二次开发。
