# 05 · 移动预测引擎

## 1. 目标

反作弊不能只看「位移大小是否合理」，还要判断「在当前世界、当前状态、当前输入下，这个位移是否可能」。Yuki 的预测引擎采用如下思路：

1. 用客户端数据包重建世界与实体；
2. 枚举本 tick 所有可能的初始速度（含输入、击退、爆炸、流体、活塞、0.03 容差等）；
3. 对每个候选速度做完整物理模拟（碰撞、踩踏、液体、载具）；
4. 取「最接近实际位移」的预测结果，偏移量交给 PostPrediction 检查判定。

入口：[MotionRunner.java](../../src/main/java/cn/aeth520/yuki/motion/MotionRunner.java)

## 2. `MotionRunner`

### 2.1 入口方法

```java
public void processAndCheckMovementPacket(PositionUpdate data)
```

- 若玩家在未加载区块内且未传送 → `SetbackTeleportUtil.executeForceResync()`；
- 调用 `check(data)`；
- 记录预测耗时（移动平均，供性能诊断）。

### 2.2 `check()` 的执行顺序

```mermaid
flowchart TD
    A[收到位置更新] --> B{isTeleport?}
    B -->|是| T[handleTeleport]
    B -->|否| C[movementPackets++ / onGround 同步]
    C --> D[边缘卡角检测]
    D --> E[活塞区域 tick / 实体 tick]
    E --> F[载具切换处理]
    F --> G[床状态处理]
    G --> H[setupPreMovementState]
    H --> I[calculateAndValidateMovement]
    I --> J[trackStateChanges / Riptide]
    J --> K[scanBlockMaterialsAndUncertainty]
    K --> L[runPredictionEngine]
    L --> M[handleOffsetAndSetbackValidation]
    M --> N[handlePostPredictionCleanup / endOfTick]
```

关键点：

- **传送包**：清空客户端速度、重置传送计时、强制豁免爆炸/击退、重建包围盒，直接判定预测完成（偏移 0）。
- **边缘卡角（edge stuck）**：沿 NE/NW/SE/SW 四方向做 `maybeBackOffFromEdge`，把卡角方向写入 `uncertaintyHandler.lastStuck*`，避免把服务端碰撞修正误判为作弊。
- **0.03 容差**：1.13+ 客户端存在 0.03 微小位移，预测会加入专门候选速度并调整包围盒。
- **偏移与回退**：预测完成后比较实际位移，超过阈值时由具体检查 `flag`，必要时 `SetbackTeleportUtil` 回退。
- **0.03 不确定性的重置条件**（26.12.4 起）：`player.skippedTickInActualMovement || !wasChecked`
  之外，新增排除「本 tick 的预测击退其实是插件自己下发的 setback 回弹」
  （`player.couldSkipTick && predictedVelocity.isKnockback() && !predictedVelocity.isSetbackKb(player)`）。
  否则 1.9–1.21.1 的玩家在击退落地前一 tick 往回走时会被 Post 误判。

## 3. 预测管线（`motion.engine`）

| 类 | 场景 |
|----|------|
| `PredictionEngine` | 通用入口：`guessBestMovement(speed, player)` 枚举候选速度并做碰撞模拟 |
| `PredictionEngineNormal` | 地面/空中常规移动 |
| `PredictionEngineWater` | 1.13+ 水中移动 |
| `PredictionEngineWaterLegacy` | 旧版水中移动 |
| `PredictionEngineLava` | 岩浆 |
| `PredictionEngineElytra` | 鞘翅滑翔 |
| `motion.engine.input.InputTransformerFactory` | 输入向量变换（不同客户端版本/输入法） |
| `motion.engine.rideable.PredictionEngineBoat` | 船类载具 |

`PredictionEngine` 的候选速度来源，分三步叠加：

1. **起始速度**（`fetchPossibleStartTickVectors` → `player.getPossibleVelocities()`）
   - `clientVelocity` 本身（`FrameKind.Normal`）；
   - 游泳跳（`canSwimHop` 且不在地面时，Y 固定 0.3）；
   - 激流旋转攻击（`riptideSpinAttackTicks` 且有实体被卷中时，速度乘 −0.2）；
   - 攀爬（`lastWasClimbing`）；
   - 击退（`firstBreadKB` / `likelyKB`，`FrameKind.Knockback`）；
   - 爆炸（`likelyExplosions` / `firstBreadExplosion`，`FrameKind.Explosion`）；
   - 再经 `addFluidPushingToStartingVectors`（`baseTickAddition`、`baseTickWaterPushing`）、
     `addAttackSlowToPossibilities`（乘 0.6）、`addNonEffectiveAI`（载具 ×0.98）、
     `applyMovementThreshold`（0.003，1.8 为 0.005）修正。
2. **0.03 容差候选**（`addZeroPointThreeToPossibilities`，仅在 `couldSkipTick` 时）：零向量、
   仅垂直分量、贴流体 0.3、贴可攀爬 0.2、跳跃、爆炸、激流。
3. **输入枚举**（`loopVectors`）：按 `InputSnapshot`（1.21.2+）或「是否疾跑/游泳」推导
   forward/strafe 的取值区间，逐组合生成 `FrameKind.InputResult`，再叠加潜行减速
   （`isSlowMovement`）、使用物品减速（`isSlowedByUsingItem`）与卡墙速度
   （`stuckSpeedMultiplier`）。

候选按 `sortVectorData` 排序（爆炸/击退/0.03 降权，物品切换/一阶击退加权，落地朝上加权，
同分时按与实际位移的距离平方），逐个做碰撞模拟，记录 `bestInput` 与 `bestCollisionVel`，
最终写入 `player.predictedVelocity`。

## 4. 移动类型分派（`motion.tick`）

| 类 | 适用实体 |
|----|----------|
| `MovementTicker` | 抽象基类 |
| `MovementTickerPlayer` | 玩家本体（默认） |
| `MovementTickerRideable` | 可骑乘实体基类 |
| `MovementTickerLivingVehicle` | 生物载具（马、猪、炽足兽等） |
| `MovementTickerHorse` / `MovementTickerPig` / `MovementTickerStrider` | 具体生物载具 |
| `MovementTickerCamel` / `MovementTickerHappyGhast` / `MovementTickerNautilus` | 新版本/新实体 |
| `PredictionEngineBoat`（`motion/engine/rideable`） | 船 |

载具预测由 `VehiclePredictionDriver` / `VehicleCheck` 管线驱动。

## 5. 基础 tick：`PlayerBaseTick`

[PlayerBaseTick.java](../../src/main/java/cn/aeth520/yuki/motion/PlayerBaseTick.java)

| 方法 | 作用 |
|------|------|
| `doBaseTick(PlayerSession)` | 每 tick 的公共前置：飞行潜行下压、流体推动、入水/熔岩状态、眼内流体、游泳姿态、减速判定、卡墙修正、旧版玩家尺寸 |
| `canEnterPose(player, pose, x, y, z)` | 用缩放后的碰撞箱判断能否进入某姿态 |
| `updateInWaterStateAndDoFluidPushing` | 水/熔岩推动与泡柱 |
| `updateFluidOnEyes` | 眼内流体判定 |
| `updateSwimming` / `updatePlayerSize` | 姿态与尺寸 |

姿态（`Pose`）会影响碰撞箱宽高，是判断游泳、爬行、鞘翅的关键。

## 6. 不确定性建模

### 6.1 `UncertaintyWindow`

[UncertaintyWindow.java](../../src/main/java/cn/aeth520/yuki/motion/UncertaintyWindow.java)

维护「这 tick 有多少合法误差」：

| 字段 | 含义 |
|------|------|
| `xPositiveUncertainty` / `xNegativeUncertainty` / 同 Y/Z | 各方向允许偏移 |
| `thisTickSlimeBlockUncertainty` / `nextTickSlimeBlockUncertainty` | 史莱姆/床弹性 |
| `pistonX/Y/Z` | 活塞推动平滑窗口（5 tick） |
| `isSteppingOnSlime/Ice/Honey/Farmland/Fence/Carpet` | 踩踏材料标记 |
| `onGroundUncertain` / `lastPacketWasGroundPacket` | 地面状态不确定 |
| `collidingEntities` / `riptideEntities` / `fishingRodPulls` | 实体碰撞/激流/鱼竿 |
| `isNearBubbleColumn` / `isNearScaffolding` / `isNearShulker` / `isNearGlitchyBlock` | 复杂方块邻域 |
| `lastStuckEast/West/North/South` | 边缘卡角计时 |

检查通过 `player.uncertaintyHandler` 读取这些值，把合法误差从偏移中扣除。

### 6.2 `PointThreeEstimator`

[PointThreeEstimator.java](../../src/main/java/cn/aeth520/yuki/motion/PointThreeEstimator.java)

处理「0.03 客户端容差」与「能否跳过 tick」：

- `determineCanSkipTick(speed, candidates)` 判断本 tick 是否可能被客户端跳过；
- 识别靠近流体、传送门、可攀爬方块、气泡柱、悬浮（levitation）等会引入 0.03 的场景；
- 结果影响 `PlayerSession.couldSkipTick` 与候选速度集合。

### 6.3 `SneakingEstimator`

[SneakingEstimator.java](../../src/main/java/cn/aeth520/yuki/motion/SneakingEstimator.java) 作为 `PostPredictionCheck`，保存候选速度并估计玩家是否在潜行，供后续 tick 使用。

### 6.4 `GhostBlockScanner`

[GhostBlockScanner.java](../../src/main/java/cn/aeth520/yuki/motion/GhostBlockScanner.java) 检测「客户端认为存在、服务端已消失」的幽灵方块，触发 `GhostBlockEvent` 并影响 `ignore-ghost-block` 配置。

## 7. 流体与方块效果

> 早期版本这里曾有 `motion.fluid.*` 与 `motion.blockeffects.*` 两套抽象，
> 但它们从未被接入预测主流程，属于死代码，已在 26.12.2 中删除。**当前的真实实现是内联的**：

| 位置 | 作用 |
|------|------|
| [`PlayerBaseTick.updateInWaterStateAndDoWaterCurrentPushing`](../../src/main/java/cn/aeth520/yuki/motion/PlayerBaseTick.java) | 水中/岩浆状态与流体推动（`>= V_1_13` 走 Modern，否则 Legacy） |
| [`Collisions.onInsideBlock`](../../src/main/java/cn/aeth520/yuki/protocol/nms/Collisions.java) | 方块内效果内联实现：蛛网、甜浆果、粉雪、灵魂沙、岩浆、气泡柱、蜂蜜块等 |
| `block/physics/*`（在 `protocol.nms` 侧） | 具体物理参数 |

如果需要按版本区分方块效果（例如为方块效果遍历设置分段上限），
应当在 `Collisions.onInsideBlock` / `applyEffectsFromBlocks` 内做版本分档，而不是恢复上述已删除的包。

## 8. 回退系统：`SetbackTeleportUtil`

[SetbackTeleportUtil.java](../../src/main/java/cn/aeth520/yuki/runtime/SetbackTeleportUtil.java)（`@CheckData(utilityClass = true)`，作为 `PostPredictionCheck` 注册）

核心职责：

| 成员/方法 | 说明 |
|-----------|------|
| `pendingTeleports: ConcurrentLinkedQueue<TeleportData>` | 待发送/待确认的传送队列 |
| `hasAcceptedSpawnTeleport` | 出生传送是否已确认 |
| `lastPredictionOffset` / `ticksSinceCleanPosition` / `cleanPositionThreshold` | 只记录「预测偏移足够小」的干净位置，避免回退到作弊位置 |
| `advantageGained` / `maxAdvantageGained` | 追踪作弊获得的位移优势，限制累计 |
| `executeViolationSetback()` | 违规回退（检查调用） |
| `executeNonSimulatingSetback()` | 非模拟回退（惩罚 `[setback]` 使用） |
| `executeForceResync()` | 强制重新同步（未加载区块/异常状态） |
| `onPredictionComplete(PredictionComplete)` | 预测完成后决定是否接受传送/更新干净位置 |
| `shouldBlockMovement()` | 是否应阻止本次移动（用于取消包） |
| `insideUnloadedChunk()` | 是否处于未加载区块 |
| `isSendingSetback` | 正在回退标记（EXEMPT 使用） |

回退发包通过 `WrapperPlayServerPlayerPositionAndRotation` 等 PacketEvents 包装器完成，并处理相对坐标标志（PacketEvents 的 `RelativeFlag`）。

## 9. 版本与载具注意事项

- 载具预测在 1.9 前后差异巨大（骑乘偏移、船实体 ID、鞍）；
- 1.8 客户端经 ViaVersion 连入时包时序被翻译层改变，发包顺序类检查易误判；
- `MovementTicker` 子类按实体类型选择，新增实体（骆驼、快乐恶魂、鹦鹉螺）都有独立实现；
- `UncertaintyWindow` 的史莱姆/床/活塞逻辑必须覆盖多 tick，单 tick 判断会漏。

## 10. 性能

- 预测结果与偏移计算全部在 Netty 线程完成，**禁止阻塞**；
- `MotionRunner.predictionNanos` / `longPredictionNanos` 是滑动平均，供 `/yuki perf` 观察；
- 候选速度数量随状态增长（载具/流体/0.03/击退），必要时用 `PointThreeEstimator` 提前裁剪。

---

下一步：[06 · 世界、方块与碰撞](06-world-block-collision.md)
