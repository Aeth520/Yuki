# 03 · 玩家数据与运行时状态

## 1. 为什么有 `PlayerSession`

反作弊需要「在任意数据包到达的瞬间」知道玩家的完整状态：位置、速度、姿态、世界方块、实体、背包、延迟、采样历史。Yuki 用 `PlayerSession` 承载这些信息，它同时是：

- 所有检查的构造参数（`Check(PlayerSession player)`）；
- 对外 API `PlayerAPI`/`AntiCheatUser` 的实现；
- 延迟补偿镜像（`Compensated*`）的持有者；
- 检查线程与主线程交互的边界对象。

源码：[PlayerSession.java](../../src/main/java/cn/aeth520/yuki/player/PlayerSession.java)（1105 行）

## 2. 身份与会话资源

```java
public final UUID uuid;                       // 玩家 UUID
public final User user;                       // PacketEvents User（通道/版本/连接状态）
public final CheckManager checkManager;       // 全部检查实例
public final PunishmentManager punishmentManager;
public final MotionRunner movementCheckRunner;
public final SyncedTags tagManager;
public final PacketActionProcessor packetActionProcessor;
public final RotateProcessor rotateProcessor;
public final ClickProcessor clickProcessor;
public final UncertaintyWindow uncertaintyHandler;
public final ClientWorld clientWorld;
public final ClientEntities clientEntities;
public final PointThreeEstimator pointThreeEstimator;
public ExemptProcessor exemptProcessor;
```

这些字段在构造函数中按依赖顺序创建；`CheckRegistry` 实例化检查时会把 `ClickProcessor`、`PacketActionProcessor` 等作为「特殊检查」放入管线（详见 [04](04-check-system.md)）。

## 3. 运行时状态分组

`PlayerSession` 的公开字段非常多，按用途可分：

| 分组 | 典型字段 | 用途 |
|------|----------|------|
| 坐标/朝向 | `x, y, z, lastX, lastY, lastZ, yaw, pitch, lastYaw, lastPitch` | 移动预测与朝向检查 |
| 地面/姿态 | `onGround, lastOnGround, serverOnGround, isSneaking, isSprinting, isFlying, isGliding, isSwimming, isClimbing` | 运动状态机 |
| 速度/位移 | `deltaX/Y/Z, deltaXZ, acceleration, lastDelta*` | 运动差分 |
| 载具 | `vehicleX/Y/Z, vehicleDelta*, vehicleTicks` | 载具预测 |
| 计时器 | `lastBlockDig, respawnTick, sinceRiptideSpinTick, elytraTicks, fireworkBoostTicks, sinceChangeGamemodeTick, ...` | 各类「N tick 内豁免」 |
| 惩罚标记 | `punish, cancelCommand` | 防止同 tick 重复惩罚 |
| 交互标记 | `isAttacking, digging, placing, dropItem, finishDigging` | 动作类检查 |
| 环境 | `inWeb, fluidOnEyes, isInBed, bedPosition, dimensionType, gamemode` | 豁免/物理 |
| 延迟 | `lagging, lastFlying, lastFlyingDelay, lastDelayedFlyingPacket` | 延迟判定 |

> 设计约定：状态字段由数据包监听器与预测引擎写入，检查只读；跨线程可见性依赖 Netty 单通道事件循环（同玩家包按序处理）。

## 4. 关键方法

| 方法 | 说明 |
|------|------|
| `updatePermissions()` | 读取 `yuki.exempt.modifypacket`、`yuki.exempt.setback`，并异步刷新每个检查的 `yuki.exempt.<configName>` 豁免。 |
| `runSafely(Runnable)` | 通过 `ChannelHelper.runInEventLoop(user.getChannel(), runnable)` 在玩家通道事件循环中执行，保证顺序。 |
| `addRealTimeTask(transaction, runnable)` / `addRealTimeTaskAsync(...)` | 基于事务 ID 的「实时任务」：当对应事务确认到达时执行，用于延迟补偿后的判定。 |
| `calculateSensitivity()` | 从采样队列反推鼠标灵敏度（重复 GCD 桶收敛），是大量 Aim/Analysis 检查的前置门。 |
| `isLagging()/isMoveLagging()/isFlyingLagging()` | 延迟标记，供 `ExemptType.LAGGING` 等使用。 |
| `getTPS()` | 当前服务器 TPS，供每检查 `max-tps` 阈值使用。 |
| `mitigateDamage(name)` | 缓解伤害（配合惩罚策略）。 |

## 5. `SessionRegistry`

源码：[SessionRegistry.java](../../src/main/java/cn/aeth520/yuki/runtime/SessionRegistry.java)

| 成员/方法 | 说明 |
|-----------|------|
| `sessionMap: Map<UUID, PlayerSession>` | 并发映射，所有在线被检查玩家 |
| `exemptUsers: Set<User>` | 豁免用户（开服已在线的玩家、拥有 `yuki.exempt` 的玩家） |
| `shouldCheck(User)` | 检查通道是否打开、是否在豁免集合、是否拥有 `yuki.exempt` |
| `addUser(User)` | 通过判定后创建 `PlayerSession` |
| `getPlayer(User/OfflinePlayer/UUID)` | 多态查询；支持离线玩家构造临时 `User` |
| `remove(User)` / `onDisconnect(User)` | 清理并通知 AlertManager/SpectateManager |
| `createUser(OfflinePlayer)` | 从 Bukkit 玩家通道构造 PacketEvents `User` |
| `getEntries()` / `size()` | 遍历所有在线数据 |

## 6. 延迟补偿镜像（`util.client`）

| 类 | 职责 |
|----|------|
| `ClientWorld` | 由区块/方块数据包重建的世界：`Long2ObjectMap<Column> chunks`、激活活塞集合、打开的潜影盒集合；提供方块状态读取、放置/破坏预测、边界高度等。`blockVersion` 固定为服务端版本对应的客户端版本，跨版本一致。 |
| `ClientEntities` | 客户端视角实体表（含自身 `TrackedEntitySelf`、坐骑、目标、BossBar/Tracker 数据）。 |
| `ClientInventory` | 背包/容器镜像：槽位、手持物品、窗口状态、重同步标记（`markSlotAsResyncing` 等）。 |
| `CooldownTimeline` | 攻击冷却/武器冷却补偿。 |
| `FireworkTracker` | 烟花推进（鞘翅加速）状态。 |
| `LatencyUtils` / `ILatencyUtils` | 事务队列、Ping 计算、实时任务调度基础。 |

`ClientWorld` 是 589 行的核心类，处理：
- 区块列加载/卸载与高度范围；
- 读取方块 `WrappedBlockState`；
- `startPredicting()`/`stopPredicting()` 包放置预测的沙盒；
- 活塞/潜影盒/流体刻度的 tick；
- 与 `BlockShapes` 协作产出碰撞箱。

## 7. `state` 子包

值对象与采样记录都放在 `state/`，按「属于谁」分三个子包。它们都是不可变或短生命周期的纯数据，不含逻辑。

### 7.1 `state.player`

| 类 | 说明 |
|----|------|
| `PacketState` | 数据包层状态：最近声称位置、是否传送包、1.17 重复包标记、手持槽位、是否因使用物品减速、`cancelDuplicatePacket` 等 |
| `AimSample` / `HeadAngle` | 朝向采样与头部朝向 |
| `BlockHit` | 射线命中结果（方块位置、面、距离） |
| `InputSnapshot` | 客户端输入（前后左右/跳跃/潜行） |
| `CooldownRecord` | 冷却计时 |
| `FreezeRegistry` | 冻结状态（管理员 freeze） |

### 7.2 `state.movement`

| 类 | 说明 |
|----|------|
| `VelocityUpdate` | 速度向量 + 向量类型（普通/击退/爆炸/载具等），预测候选集合元素 |
| `MovementFrame` | 单个 tick 的移动帧（输入、位移、状态） |
| `EntitySnapshot` | 实体追踪（目标位置插值） |
| `PackedPosition` | 位置历史 |
| `ReachInterpolation` | 攻击距离插值计算 |
| `SetbackRecord` | 回退目标状态快照 |
| `TeleportSnapshot` / `TeleportAcceptance` | 服务端传送处理与接受确认 |
| `VehicleFrame` | 载具运动帧 |

### 7.3 `state.block`

| 类 | 说明 |
|----|------|
| `PendingPlace` | 放置包的延迟重放快照（位置、朝向、潜行、包装器） |
| `PredictedBlock` | 方块预测条目 |
| `SupportBlock` | 主支撑方块（脚下平台）追踪 |
| `PistonState` | 活塞推动状态 |
| `ShulkerState` | 潜影盒开合与碰撞 |

### 7.4 `state.util`

`Pair`、`KeyedPair`（二元组）、`InstanceStamp`（最近一次实例，用于跨检查共享）。

## 8. 与检查的关系

- 检查构造时拿到 `PlayerSession`，通过 `player.checkManager` 获取其它检查（如 `ClientInventory`、`VelocityIgnore`）。
- 检查读取 `player.clientWorld` 判断方块，读取 `player.clientEntities` 判断实体，读取 `player.packetStateData` 判断包状态。
- 检查写入 VL 后由 `player.punishmentManager.handleViolation(this)` 进入惩罚流程（见 [09](09-punishment-alerts.md)）。

---

下一步：[04 · 检查体系](04-check-system.md)
