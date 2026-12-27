# 04 · 检查体系（Checks）

## 1. 组成

| 组成 | 文件 | 作用 |
|------|------|------|
| `AbstractCheck` | [AbstractCheck.java](../../src/main/java/cn/aeth520/yuki/api/AbstractCheck.java) | 检查的统一接口，供 API/GUI/惩罚系统读取元信息 |
| `Check` | [Check.java](../../src/main/java/cn/aeth520/yuki/check/Check.java) | 所有检查的基类，实现 VL、豁免、告警、Setback、缓解 |
| `@CheckData` | [CheckData.java](../../src/main/java/cn/aeth520/yuki/check/CheckData.java) | 类级注解，声明名称、类型、衰减、回退阈值等 |
| 类型接口 | `check/type/*.java` | 定义检查能接收的事件签名 |
| `CheckRegistry` | [CheckRegistry.java](../../src/main/java/cn/aeth520/yuki/runtime/CheckRegistry.java) | 检查类 → 处理阶段的单一声明表 |
| `CheckPhase` | [CheckPhase.java](../../src/main/java/cn/aeth520/yuki/runtime/CheckPhase.java) | 处理阶段枚举，每个阶段绑定一个必须实现的接口 |
| `CheckIndex` | [CheckIndex.java](../../src/main/java/cn/aeth520/yuki/runtime/CheckIndex.java) | 每玩家检查实例容器与分发器 |
| `CheckStatistics` | [CheckStatistics.java](../../src/main/java/cn/aeth520/yuki/check/CheckStatistics.java) | 按检查聚合的全局统计（traffic/pass/fail/violation） |

## 2. 注解 `@CheckData`

```java
@CheckData(
    name = "RotationAngleStall",                 // 展示名
    configName = "DEFAULT",        // 配置键，DEFAULT 时= name
    description = "NONE",          // 描述（告警 hover 使用）
    type = CheckType.NONE,         // 分类
    decay = 0.35,                  // VL 衰减
    setback = 40,                  // 回退阈值（VL）
    experimental = false,          // 实验性（需 function.experimental=true 或 function.experimental-checks 列出本检查）
    utilityClass = false,          // 工具类（不注册权限、不计入列表）
    mitigation = MitigationStrategy.CAREFUL // 缓解策略
)
```

`Check` 构造函数通过反射读取注解，并按 `configName` 从 `punishments.yml` 反查该检查的最大 VL（`getMaxVLFromConfig`），结果缓存到静态 `maxVLCache`。

## 3. `Check` 的核心字段

| 字段 | 来源 | 说明 |
|------|------|------|
| `violations` / `lastViolations` | 运行时 | 当前/上次 VL |
| `buffer` | 检查自维护 | 连续异常缓冲，可替代部分 VL 逻辑 |
| `decay` | 注解 + `check.yml` 覆盖 | 每次 `rewardVL()` 衰减量 |
| `setbackVL` | 注解 + `check.yml` 覆盖 | 高于该值触发回退；`-1` 视为无穷大 |
| `maxVL` | `punishments.yml` 反查 | 告警 hover 展示的最大 VL |
| `maxTps` / `maxMspt` | `check.yml` 或全局 | 低于 TPS / 高于 MSPT 时停止标记 |
| `mitigationStrategy` | 注解 + `check.yml` | 控制回退/热键栏/使用物品重置 |
| `experimental` | 注解 + 全局开关 | 实验性检查需显式开启 |
| `utilityClass` | 注解 | 工具类检查（GhostBlock、Setback 等） |
| `exempted` | 权限 | `yuki.exempt.<configName>` 命中时置位 |

`maxTps`/`maxMspt` 的全局回退键是 `function.limit.max-tps`；每检查可用 `{configName}.max-tps` / `{configName}.max-mspt` 覆盖。

## 4. 标记（Flag）流程

```mermaid
flowchart TD
    A[检查判定异常] --> B[flag&#40;&#41;]
    B --> C{canFlagOrAlert&#40;&#41;}
    C -->|exempt/实验性关闭/服务器卡顿| F[返回 false 并计 fails]
    C -->|允许| D[调用 FlagEvent&#40;异步&#41;]
    D --> E{Reaction}
    E -->|IGNORE| F
    E -->|INTERRUPT| G[VL++ 但不告警/不惩罚]
    E -->|INTERRUPT_AND_REPORT| H[VL++ → penalties.handleViolation&#40;&#41;]
    H --> I[handleAlert → 渲染告警/执行命令]
```

### 4.1 关键方法

| 方法 | 行为 |
|------|------|
| `flag()` | 统计 → 豁免判定 → 触发 `FlagEvent` → 保存 `lastFlagReaction` → VL++ → 调 `handleViolation()` |
| `flagAndAlert(String verbose)` | `flag()` 成功后再 `alert(verbose)` |
| `flagWithSetback()` / `flagAndAlertWithSetback()` | flag 后按 `setbackVL` 执行回退 |
| `alert(String verbose)` | 再次过豁免 → `Reaction.shouldSkipAlert()` → `penalties.handleAlert(...)` |
| `rewardVL()` | VL 减去 `decay`，并计 pass 统计 |
| `rewardBufferAndVL()` | buffer 为 0 时衰减 VL，否则衰减 buffer |
| `setbackIfAboveSetbackVL()` | 超过 `setbackVL` → `SetbackEvent` → `SetbackTeleports.executeViolationSetback()` |
| `setbackIfAboveSetbackVLGuarded(deviation)` | 防误判回退：小偏移（<0.25）且 VL<100 时消耗缓冲点而不回退 |
| `shuffleHotbar()` | 随机切换手持槽位并发包，打乱自动格挡/自动工具 |
| `resetPlayerUseItem(Player)` | 重置玩家「正在使用物品」状态 |
| `kickPlayer()` | 直接踢出（带语言文本） |

### 4.2 豁免判定（`canFlagOrAlert`）

按顺序：

1. `player.exemptions.canFlag(this)`：
   - `data.bypass`、`!isEnabled()`、`noModifyPacketPermission`、`utilityClass`；
   - `maxTps > 0 && player.getTPS() < maxTps`；
2. 本检查 `exempted` 权限位；
3. 实验性检查且 `function.experimental=false`、检查名（`name` 或 `configName`）也不在 `function.experimental-checks` 中；
4. `LagProbe.isLagging()` → 输出 lag-track 消息（可选堆栈）并拒绝标记。

## 5. 检查类型与管线

### 5.1 类型接口（`check/type`）

| 接口 | 回调 |
|------|------|
| `PacketCheck` | `onPacketReceive(PacketReceiveEvent)`、`onPacketSend(PacketSendEvent)` |
| `RotationCheck` | `process(RotationUpdate)` |
| `PositionCheck` | `onPositionUpdate(PositionUpdate)` |
| `PostPredictionCheck` | `onPredictionComplete(PredictionComplete)`（通常实现 PacketCheck 的方法） |
| `VehicleCheck` | `process(VehiclePositionUpdate)` |
| `BlockPlaceCheck` | `onBlockPlace(BlockPlace)`、`onPostFlyingBlockPlace(BlockPlace)` |
| `BlockBreakCheck` | `onBlockBreak(BlockBreak)`、`onPostFlyingBlockBreak(BlockBreak)` |
| `InventoryCheck` | 背包相关检查的标记接口 |

### 5.2 阶段（`CheckRegistry` 的单一声明表）

注册只有一处：`CheckRegistry.DECLARATIONS` 里每个检查一行 `declare(类, 构造工厂, 阶段…)`。
阶段由 `CheckPhase` 枚举定义，每个阶段绑定一个必须实现的接口——声明到不能服务的阶段会在
启动时抛 `IllegalStateException`，而不是静默收不到回调。

| `CheckPhase` | 必需接口 | 触发时机 |
|--------------|----------|----------|
| `PACKET` | `PacketCheck` | 普通数据包收发 |
| `PRE_VIA_PACKET` | `PacketCheck` | Via 翻译前的数据包 |
| `PRE_PREDICTION` | `PacketCheck` | 预测前的移动包 |
| `POSITION` | `PositionCheck` | 位置更新 |
| `ROTATION` | `RotationCheck` | 朝向更新 |
| `VEHICLE` | `VehicleCheck` | 载具位置更新 |
| `PRE_VIA_POST_PREDICTION` | `PostPredictionCheck` | Via 前 + 预测完成 |
| `POST_PREDICTION` | `PostPredictionCheck` | 预测完成后 |
| `BLOCK_PLACE` | `BlockPlaceCheck` | 方块放置 |
| `BLOCK_BREAK` | `BlockBreakCheck` | 方块破坏 |

`CheckIndex` 构造时按阶段调用 `CheckRegistry.fill(phase, map, player)` 把实例装进对应桶。
一个类可以声明在多个阶段（写成 `declare(X.class, X::new, POSITION, ROTATION)`），此时每个
阶段各持一份独立实例，不共享 buffer。

「特殊检查」不 new，而是取玩家已有实例，用工厂方法表达：

- `ClickTracker`、`PacketActions` 的工厂取 `player.getClickTracker()`
  等已有对象，声明在 `PACKET`；
- `FireworkTracker`、`LastInstances` 的工厂取 `player.fireworkTracker` 等字段，
  声明在 `POST_PREDICTION`。

### 5.3 `CheckIndex` 分发 API

| 方法 | 调用的阶段桶 |
|------|----------|
| `onPacketReceive` | packetChecks + postPrediction + blockPlace |
| `onPreViaPacketReceive` | preViaPacket + preViaPostPrediction + blockBreak |
| `onPrePredictionReceivePacket` | prePrediction + blockBreak |
| `onPacketSend` / `onPreViaPacketSend` | 对应包的发送回调 |
| `onPositionUpdate` | positionCheck |
| `onRotationUpdate` | rotationCheck + blockPlaceCheck |
| `onVehiclePositionUpdate` | vehicleCheck |
| `onPredictionFinish` | postPrediction + blockPlace + preViaPostPrediction |
| `onBlockPlace` / `onPostFlyingBlockPlace` | blockPlaceCheck |
| `onBlockBreak` / `onPostFlyingBlockBreak` | blockBreakCheck |

> **注意**：pre-via 检查（`ClientMessageSpam`、`MessageRepetition`、`PacketJumpBoost`、`PacketKeepAliveEcho`、`PacketEntityExistence`、`PacketSprintAction`、`SlotRangeSwitch`）只由 `onPreViaPacketReceive` /
> `onPreViaPacketSend` 派发。26.12.4 之前 `onPacketReceive` 会重复派发一遍，导致这些检查每包
> 被调用两次、`buffer` 翻倍，已在 26.12.4 修正。

`CheckIndex` 还提供类型安全的获取器：`getCheck(Class)`、`getPacketCheck`、`getPositionCheck`、`getRotationCheck`、`getBlockPlaceCheck`、`getPostPredictionCheck`，以及语义化快捷方法（`getEntityReplication()`、`getInventory()`、`getExplosion()`、`getKnockback()`、`getCooldownTimeline()`、`getSetbacks()`、`getMovementValidation()` 等）。

### 5.4 权限注册

`CheckIndex.init()` 异步收集所有非 `utilityClass` 检查的 `configName`，注册 `yuki.exempt.<configName 小写>`，默认 `PermissionDefault.FALSE`。这保证每个检查都能被单独豁免，而不需要预先写死在 `plugin.yml`。

## 6. 检查分类（`CheckType`）

`CheckType` 是纯枚举，不依赖 Bukkit：

| 组 | 枚举 |
|----|------|
| 移动 | `ELYTRA, GROUNDSPOOF, NOSLOW, MOVEMENT_VALIDATION, PHASE, SPRINT, VEHICLE` |
| 战斗 | `AIM, ANALYSIS, AUTOBLOCK, KILLAURA, REACH, VELOCITY` |
| 玩家 | `AIRPLACE, AUTOCLICKER, AUTOTOTEM, BADPACKETS, BARITONE, BLINK, BREAK, CRASH, ENTITY, EXPLOIT, IMPOSSIBLE, INTERACT, FASTPLACE, INVENTORY, PINGSPOOF, POST, SCAFFOLD, TIMER, XRAY, MULTIACTIONS` |
| 杂项 | `CLIENT, SPAM, CHAT` |
| 其它 | `NONE` |

`check/` 下按域分层：combat 99、player 128、movement 31、misc 11、util 20、type 8、根 3（共 300 个类，含框架与工具类）。其中带 `@CheckData` 的类 257 个，去掉 9 个 `utilityClass` 后实际检测类 248 个，按域为 combat 84、player 127、movement 31、misc 6。

## 7. 检查工具（`check/util`）

### 7.1 豁免

| 类 | 作用 |
|----|------|
| `Exemptions` | 每玩家统一豁免判定入口：`canProcess` / `canFlag` / `isExempt(ExemptType...)` |
| `ExemptType` | 枚举式豁免条件，值是一个 `Function<PlayerSession, Boolean>`（JOIN、TELEPORT、FLYING、VOID、HIGH_C00 等 60+ 项） |
| `ExemptConfig` / `ExemptCondition` / `ExemptRoutine` | 可配置的豁免规则（组合条件/流程） |

### 7.2 缓冲与统计

| 类 | 作用 |
|----|------|
| `ViolationBuffer` | 时间窗口内的「点数预算」，用于防误判回退（窗口 8 点 / 8 秒 / 1 小时重置） |
| `CheckStatistics` | 全局按 `configName` 聚合：processed / passed / fails / violations |

### 7.3 处理器

| 类 | 作用 |
|----|------|
| `RotationTracker` | 朝向采样、`getDeltaYaw()`（处理 360° 环绕）、灵敏度/GCD 反推 |
| `Cinematic` | 平滑/电影式镜头检测 |
| `ClickTracker` | CPS 采样、点击间隔统计 |
| `check/util/rotation/*` | 瞄准检测策略（`RotationDetectionStrategy`、`StatisticalDetectionStrategy`、`Rotation`、`DetectionContext`） |

### 7.4 其它 handler

都在 `check/util/handler/`：`AbilitySync`（飞行/能力同步）、`PacketCanceller`（取消包）、`PayloadValidator`（自定义载荷校验）、`PredictionDriver`（预测分发）、`VehiclePredictionDriver`（载具预测）、`PredictionDebugOverlay` 与 `RotationDebugOverlay`（调试渲染）。

## 8. 新增检查的步骤

1. 选择类型接口（`PacketCheck`/`RotationCheck`/`PositionCheck`/`PostPredictionCheck`/`BlockPlaceCheck`/`BlockBreakCheck`/`VehicleCheck`），继承 `Check`；
2. 加 `@CheckData(name, type, decay, setback, ...)`；
3. 在 `CheckRegistry.DECLARATIONS` 加一行 `declare(类, 类::new, 阶段)`（决定处理阶段）；
4. `checks/zh.yml` 与 `checks/en.yml` 同步加配置段；
5. 如需惩罚，`punishments/zh.yml` 与 `punishments/en.yml` 同步加 `checks` 引用（默认前缀匹配，`$` 精确，`!` 排除）。

> **常见陷阱**：`Penalties` 只会把 `punishments.yml` 中**被某个 group 引用到**的检查
> `setEnabled(true)`。只在 `CheckRegistry` 注册、却忘了在 `punishments.yml` 登记的检查会永远
> `isEnabled() == false`，既不检测也不报错。`SprintWater` 在 26.12.4 之前就是这种状态。

删除检查需同时删除源码、注册项与两份惩罚配置，避免残留。

## 9. 调试与统计

- `/yuki debug`、`/yuki verbose` 切换调试输出。
- `CheckStatistics` 可用于定位「有流量但从不违规（误豁免）」与「零流量（死代码）」的检查。
- 告警 verbose 由 `AlertCommands.formatVerbose` 统一为 `»` 前缀、去空行、空值 `N/A`。

---

下一步：[05 · 移动预测引擎](05-prediction-engine.md)
