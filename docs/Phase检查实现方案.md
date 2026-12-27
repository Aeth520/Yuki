# Phase（穿墙）检查实现方案

> 状态：设计定稿，待实现
> 参照：GrimAC `ac.grim.grimac.checks.impl.prediction.Phase`（GPL-3.0，本仓库 `anticheat/grim/` 下已有源码）
> 目标缺口：`docs/云服务器实测清单.md:206` 记录 `| Phase / 【穿墙】 | 卡进方块、穿墙 | ⚠️ 未实现 |`

---

## 1. 检测原理

Phase 检测的是**预测引擎自己算出来的碰撞箱，与玩家实际所在位置发生矛盾**：玩家这一 tick 移动后，自己的 boundingBox 与一个实体方块相交，而上一 tick 的 boundingBox 并没有与该方块相交。

这等价于「玩家在没有任何合法位移路径的情况下，把自己挪进了实心方块内部」。它不依赖服务端 `PlayerMoveEvent`（会被服务端自身校正掩盖），也不依赖速度偏移量（穿墙时预测往往"自洽"，offset 为 0），因此能覆盖：

- 通过传送/位置包把坐标直接写进方块内部（Phase / VClip / NoClip）
- 用活塞/船/坐骑把玩家挤进方块
- 服务端与客户端碰撞箱不一致导致的穿透（属于误判来源，需要豁免，见 §7）

判定条件是**双向几何关系**，不是「在方块里」：

```
newBB ∩ box  == true     // 这一 tick 的新箱子与方块相交
oldBB ∩ box  == false    // 上一 tick 的旧箱子与它不相交
```

只看 `newBB ∩ box` 会误判所有「站在半砖/台阶/雪层里」「站在水里贴着方块」的正常玩家——旧箱子不相交这个条件才是「刚刚穿进去」的语义。

---

## 2. Grim 原版逐行对照

原版 `Phase.java`（54 行）核心逻辑：

```java
if (!player.getSetbackTeleportUtil().blockOffsets
        && !predictionComplete.getData().isTeleport()
        && predictionComplete.isChecked()) {
    SimpleCollisionBox newBB = player.boundingBox;
    List<SimpleCollisionBox> boxes = new ArrayList<>();
    Collisions.getCollisionBoxes(player, newBB, boxes, false);
    for (SimpleCollisionBox box : boxes) {
        if (newBB.isIntersected(box) && !oldBB.isIntersected(box)) {
            if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_8)) {
                WrappedBlockState state = player.compensatedWorld.getBlock(
                        (box.minX + box.maxX) / 2, (box.minY + box.maxY) / 2, (box.minZ + box.maxZ) / 2);
                if (BlockTags.ANVIL.contains(state.getType())
                        || state.getType() == StateTypes.CHEST
                        || state.getType() == StateTypes.TRAPPED_CHEST) {
                    continue;  // 1.8 glitchy block, ignore
                }
            }
            flagWithSetback();
            return;
        }
    }
}
oldBB = player.boundingBox;
reward();
```

移植到 Yuki 时必须替换的两个 API：

| Grim | Yuki 等价物 | 说明 |
|---|---|---|
| `flagWithSetback()` | `reportAndSetback(String)` | `Check.java:223`，内部 = `reportViolation(verbose)` + `applySetbackIfOverThreshold()` |
| `reward()` | `decayViolations()` | `Check.java:231`，同时计入 `CheckStatistics.increasePasses()` |
| `player.compensatedWorld` | `player.clientWorld` | 同语义 |
| `SimpleCollisionBox` | `CuboidShape` | 同语义 |
| `Collisions.getCollisionBoxes(...)` | `Collisions.getCollisionBoxes(...)` | **签名一致**，见 §3 |

注意 Grim 的 `blockOffsets` 早退在 Yuki 里**没有等价的位置**：`MotionRunner.java:534` 只是 `if (player.getSetbackTeleports().blockOffsets) this.offset = 0;`，派发照常进行。所以 Phase **必须自己判** `player.getSetbackTeleports().blockOffsets`。

---

## 3. 已核实的落点（全部为实测签名，勿凭记忆改写）

### 3.1 基类与接口

- `Check`：`src/main/java/cn/aeth520/yuki/check/Check.java`
  - `protected final PlayerSession player`（:44）
  - `public Check(@NotNull PlayerSession player)`（:84）
  - `public boolean shouldModifyPackets()`（:153）= `player.exemptions.canProcess(this) && !exempted`
  - `reportAndSetback(String)`（:223）、`decayViolations()`（:231）、`alert(String)`（:267）、`isExempt(ExemptType...)`（:468）、`formatOffset(double)`（:406）
- `PostPredictionCheck`：`check/type/PostPredictionCheck.java`
  ```java
  interface PostPredictionCheck extends PacketCheck {
      default void onPredictionComplete(PredictionComplete predictionComplete) {}
  }
  ```
- `@CheckData`：`check/CheckData.java`，可用字段 `name / configName / description / type / decay / setback / experimental / utilityClass / mitigation`

### 3.2 数据对象

- `PredictionComplete`：`util/update/PredictionComplete.java`
  `getOffset()`、`getData()`、`isChecked()`、`isCancelPackets()`、`getIdentifier()`、`setIdentifier(int)`
- `PositionUpdate`：`util/update/PositionUpdate.java`
  `isTeleport()` ← 等同 Grim 的 `getData().isTeleport()`
- `CuboidShape`：`block/collision/shape/CuboidShape.java`
  `public double minX,minY,minZ,maxX,maxY,maxZ`、`copy()`、`isIntersected(CuboidShape)`（:255）、`isCollided`（:248，含贴边）
- `Collisions.getCollisionBoxes`：`protocol/nms/Collisions.java:163`
  ```java
  public static boolean getCollisionBoxes(PlayerSession player, CuboidShape wantedBB,
                                          List<CuboidShape> listOfBlocks, boolean onlyCheckCollide)
  ```
  传 `false` 表示收集全部箱子（Grim 的用法），传 `true` 则只做布尔判断。
- `ClientWorld.getBlock(double,double,double)`：`util/client/ClientWorld.java:570`（内部 floor 取整）
- `SetbackTeleports`：`runtime/SetbackTeleports.java`
  `public boolean blockOffsets`（:78）、`insideUnloadedChunk()`（:452）、`executeViolationSetback()`（:166）

### 3.3 派发链路（确认 Phase 能收到回调）

```
MotionRunner.handleOffsetAndSetbackValidation()
  → player.checkIndex.onPredictionFinish(new PredictionComplete(offset, update, wasChecked))   // :545
    → CheckIndex.onPredictionFinish()                                                          // :250
      → dispatch(postPredictionCheck, c -> c.onPredictionComplete(complete))
```

`dispatch`（`CheckIndex.java:191`）按 `bucket.values()` 的插入顺序遍历，bucket 是 `LinkedHashMap`，顺序由 `CheckRegistry.DECLARATIONS` 决定。Phase 不依赖顺序，可任意插入 POST_PREDICTION 段。

### 3.4 `boundingBox` 的赋值面（决定取值时机）

`player.boundingBox` 在 `onPredictionComplete` 被调用时，已经是**本 tick 预测结束后的最终碰撞箱**（`MotionRunner.java:107/208/457`、`PlayerBaseTick.java:190/223`、`PredictionEngine.java` 等）。其中 `PlayerBaseTick.java:247/253` 会临时 `expand(±movementThreshold, 0, ±movementThreshold)` 再撤回，属于内部临时状态，回调时已恢复。

因此 `oldBB` 缓存**必须在每次回调末尾无条件刷新**（无论是否 flag、是否早退），否则一次早退会让 `oldBB` 停留在 N tick 前，导致后续正常移动被判成"穿进去"。

> 这是本检查最容易写错的一点：Grim 原版在 `return`（flag 分支）时不刷新 `oldBB`，靠下一 tick 重新赋值兜底——但 Yuki 的早退分支更多（join 宽限、ghost block、unloaded chunk），必须显式保证刷新。

---

## 4. 实现代码（可直接落地）

新建 `src/main/java/cn/aeth520/yuki/check/movement/phase/Phase.java`：

```java
package cn.aeth520.yuki.check.movement.phase;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.Collisions;
import cn.aeth520.yuki.util.client.ClientWorld;
import cn.aeth520.yuki.util.math.Timestamps;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.protocol.world.states.defaulttags.BlockTags;
import com.github.retrooper.packetevents.protocol.world.states.type.StateTypes;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Phase —— 移动预测后，玩家碰撞箱与实心方块新产生的相交。
 *
 * <p>判据是双向的：本 tick 的新箱子与方块相交，且上一 tick 的旧箱子与同一方块不相交。
 * 只判前者会把所有"本来就贴着方块"的正常站姿算成作弊。</p>
 *
 * <p>1.8 及以下客户端在铁砧/箱子附近有已知的碰撞箱不同步（Grim 同款豁免），
 * 用逐箱取方块状态 + {@code uncertaintyWindow.isOrWasNearGlitchyBlock} 双重放行。</p>
 */
@CheckData(
        name = "Phase",
        configName = "Phase",
        type = CheckType.PHASE,
        description = "Moved into a solid block during movement prediction",
        decay = 0.005,
        setback = 1
)
public class Phase extends Check implements PostPredictionCheck {

    private @NotNull CuboidShape oldBB;
    private boolean ignoreGhostBlock;
    private int joinWaitTime;

    public Phase(PlayerSession player) {
        super(player);
        this.oldBB = player.boundingBox.copy();
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        final CuboidShape newBB = player.boundingBox;

        // 无论走哪条早退分支，oldBB 都必须跟到本 tick 的最终箱子。
        // 漏刷新会让 oldBB 停留在若干 tick 前，把正常移动判成穿墙。
        if (!shouldRun(predictionComplete)) {
            this.oldBB = newBB.copy();
            return;
        }

        final List<CuboidShape> boxes = new ArrayList<>();
        Collisions.getCollisionBoxes(player, newBB, boxes, false);

        for (CuboidShape box : boxes) {
            if (!newBB.isIntersected(box) || oldBB.isIntersected(box)) {
                continue;
            }

            if (isGlitchyBlock(box)) {
                continue;
            }

            reportAndSetback(verbose(box, newBB));
            this.oldBB = newBB.copy();
            return;
        }

        this.oldBB = newBB.copy();
        decayViolations();
    }

    private boolean shouldRun(PredictionComplete predictionComplete) {
        if (!predictionComplete.isChecked() || !shouldModifyPackets()) return false;
        if (!Timestamps.hasExpired(player.joinTime, joinWaitTime)) return false;
        if (predictionComplete.getData().isTeleport()) return false;

        // Grim 的 blockOffsets 早退在 Yuki 里没有对应位置（MotionRunner 只把 offset 清零），
        // 必须在这里自己判，否则回退传送落点会被当成穿墙。
        if (player.getSetbackTeleports().blockOffsets) return false;

        // 未加载区块 / 世界切换：碰撞数据本身不可信。
        if (player.getSetbackTeleports().insideUnloadedChunk()) return false;
        if (player.isWorldChange()
                && Yuki.getInstance().getPacketEngine().getServerVersion()
                        .isNewerThanOrEquals(com.github.retrooper.packetevents.protocol.player.ClientVersion.V_1_20)) {
            return false;
        }

        // 幽灵方块（服务端方块与客户端不一致）导致的假相交。
        if (!ignoreGhostBlock && cn.aeth520.yuki.util.ghostblock.GhostBlocks.isGhostBlock(player)) {
            return false;
        }

        return true;
    }

    /**
     * 1.8 及以下的铁砧 / 箱子碰撞箱与服务端不同步，Grim 同样放行。
     * 先用 Yuki 已有的 native 标记（MotionRunner 每 tick 预算），再逐箱精确取状态。
     */
    private boolean isGlitchyBlock(CuboidShape box) {
        if (player.getClientVersion().isNewerThan(ClientVersion.V_1_8)) return false;
        if (player.uncertaintyWindow.isOrWasNearGlitchyBlock) return true;

        final WrappedBlockState state = player.clientWorld.getBlock(
                (box.minX + box.maxX) / 2.0D,
                (box.minY + box.maxY) / 2.0D,
                (box.minZ + box.maxZ) / 2.0D);

        return BlockTags.ANVIL.contains(state.getType())
                || state.getType() == StateTypes.CHEST
                || state.getType() == StateTypes.TRAPPED_CHEST;
    }

    private String verbose(CuboidShape box, CuboidShape newBB) {
        final WrappedBlockState state = player.clientWorld.getBlock(
                (box.minX + box.maxX) / 2.0D,
                (box.minY + box.maxY) / 2.0D,
                (box.minZ + box.maxZ) / 2.0D);

        return "\nbox= " + String.format("%.2f, %.2f, %.2f", box.minX, box.minY, box.minZ)
                + "\nbb= " + String.format("%.3f, %.3f, %.3f", newBB.minX, newBB.minY, newBB.minZ)
                + "\nblock= " + state.getType()
                + "\noffset= " + formatOffset(predictionOffsetSnapshot());
    }

    private double predictionOffsetSnapshot() {
        return lastOffset;
    }

    private double lastOffset;

    @Override
    public void reload() {
        super.reload();
        this.ignoreGhostBlock = getConfig().getBooleanElse("Phase.ignore-ghost-block", false);
        this.joinWaitTime = (int) getConfig().getDoubleElse("Phase.join-wait-time", 3);
    }
}
```

> **实现时的两处收尾**（骨架里为了说明意图写得略直白，落地时按仓库风格整理）：
> 1. `verbose()` 里的 offset 直接从 `predictionComplete.getOffset()` 传参进来，不要额外存字段；
> 2. 三个全限定类名（`Yuki`、`GhostBlocks`、`ClientVersion`）改成正常 import。

### 4.1 为什么不用 `isCollided()`

`CuboidShape.isCollided()`（:248）把「贴边」也算相交。Phase 需要的是严格相交——站在方块顶上时 `newBB.minY == box.maxY`，用 `isCollided` 会全服误判。必须用 `isIntersected()`。

### 4.2 为什么 `decay = 0.005`

穿墙是一次性事件，不是持续性作弊。`0.005` 让 VL 几乎不衰减，一次穿墙就足够触发 `setback = 1` 的回退；同时因为不靠 buffer 累积，不会把偶发的碰撞箱抖动放大成封禁。

---

## 5. 必须同步修改的四处（漏一处就是静默失效）

### 5.1 `CheckType` 加枚举值

`src/main/java/cn/aeth520/yuki/api/enums/CheckType.java`

```java
public enum CheckType {
    ELYTRA,
    GROUNDSPOOF,
    NOSLOW,
    MOVEMENT_VALIDATION,
    PHASE,          // ← 新增
    SPRINT,
    VEHICLE,
    ...
}

public static final CheckType[] MOVEMENT = {
        ELYTRA, GROUNDSPOOF, NOSLOW, MOVEMENT_VALIDATION, PHASE, SPRINT, VEHICLE
};
```

**不要复用 `MOVEMENT_VALIDATION`**。理由：`pipeline/bukkit/MoveCancelWindow.java:33` 和 `pipeline/bukkit/hooks/WorldGuardPlacePass.java:52` 会按 `CheckType.MOVEMENT_VALIDATION` 取消 `FlagEvent`——那是给移动偏移类检查准备的服务端校正宽限。Phase 是硬判定，被这两处静默吞掉就等于没实现。

### 5.2 `CheckMenu` 加分类

`src/main/java/cn/aeth520/yuki/gui/CheckMenu.java:45-47`

```java
CATEGORY_TYPES.put("movement", List.of(
        CheckType.ELYTRA, CheckType.GROUNDSPOOF, CheckType.NOSLOW,
        CheckType.MOVEMENT_VALIDATION, CheckType.PHASE, CheckType.SPRINT, CheckType.VEHICLE));
```

### 5.3 `CheckRegistry` 加声明

`src/main/java/cn/aeth520/yuki/runtime/CheckRegistry.java:326` 之后（`MovementValidation` 那行下面）插入：

```java
declare(Phase.class, Phase::new, POST_PREDICTION),
```

同时补 `import cn.aeth520.yuki.check.movement.phase.Phase;`。

### 5.4 配置四件套

**`src/main/resources/checks/zh.yml`**（文件为 UTF-8，勿用 GBK 写回）

```yaml
# Phase 检查：检测玩家在移动预测后进入实心方块（穿墙）。
Phase:
  # ignore-ghost-block: 是否忽略幽灵方块导致的假相交。
  # 默认值: false
  ignore-ghost-block: false
  # join-wait-time: 玩家加入后的等待时间，单位秒。
  # 默认值: 3
  join-wait-time: 3
```

**`src/main/resources/checks/en.yml`**

```yaml
# Phase check: Detects a player entering a solid block after movement prediction (noclip).
Phase:
  # ignore-ghost-block: Whether to ignore false intersections caused by ghost blocks.
  # Default: false
  ignore-ghost-block: false
  # join-wait-time: Wait time after player joins, in seconds.
  # Default: 3
  join-wait-time: 3
```

**`src/main/resources/punishments/zh.yml`**（`Punishments:` → `#Movement` 段内，紧跟 `MovementValidation` 块）

```yaml
  Phase:
    remove-violations-after: 300
    checks:
      - "Phase"
    commands:
      - "1:0 [alert] &f%player% &3Phase &7» &f%verbose%"
      - "1:0 [setback]"
      - "3:1 [save]"
      - "5:0 yuki delay %random_int% kick %player% %anticheat% &7> %anticheat_color%Unfair Advantage &7[%special_random_string% m=%fast_math% S=%server%]"
```

**`src/main/resources/punishments/en.yml`**：同样一段（英文 alert 文案）。

> **这一步是生死线**：`Penalties.java:86-92` 只对 `punishments.yml` 里被某个 group 引用到的检查调 `setEnabled(true)`。只在 `CheckRegistry` 注册、漏了 punishments 的检查会永远 `isEnabled() == false`——不检测、不报错、不告警。`SprintWater` 在 26.12.4 之前就是这个状态（见 `docs/wiki/04-check-system.md:215-217`）。

---

## 6. 单测需要跟着改的地方

现有四个测试会覆盖到本次改动：

| 测试 | 影响 | 处理 |
|---|---|---|
| `CheckRegistryDeclarationTest` | 新增一行 `declare(Phase.class, Phase::new, POST_PREDICTION)` 会被正则扫到，并断言 `Phase` 实现了 `PostPredictionCheck` | 无需改测试，实现正确即通过 |
| `PunishmentConfigIntegrityTest` | 断言 `punishments.yml` 里的 `checks:` 名能在 `@CheckData` 里找到 | 新增 `Phase` 段后自动通过 |
| `CheckNameMatcherTest` | 检查名匹配规则 | 不受影响 |
| `PunishmentCommandParserTest` | 命令解析 | 新增行格式与现有一致，不受影响 |

建议**新增**一条针对性单测 `PhaseCollisionTest`，纯几何、不加载 Bukkit：

```
newBB 与 box 相交 + oldBB 不相交  → 应 flag
newBB 与 box 相交 + oldBB 也相交  → 不 flag（原本就贴着）
newBB 贴边（minY == box.maxY）    → 不 flag（isIntersected 严格语义）
```

---

## 7. 误判风险与对策

| 风险 | 成因 | 对策 |
|---|---|---|
| 半砖 / 台阶 / 雪层上跳跃 | 旧箱子在方块上方，新箱子落进方块顶部 | 已由 `isIntersected` 严格语义覆盖；若仍出现，加 `!player.isOnGround()` 之外的 `box.maxY - newBB.minY > 0.03` 门槛 |
| 船 / 矿车 / 坐骑挤压 | 载具把玩家挤进方块 | `isExempt(ExemptType.VEHICLE)` 已在 `shouldModifyPackets()` 之外，建议显式加 `if (player.inVehicle()) return false;` |
| 活塞推动 | 服务端先推方块再推玩家，客户端时序不同 | `ExemptType.SERVER_SENT_PULLBACK` 已在 `shouldModifyPackets()` 覆盖；活塞另需 `uncertaintyWindow` 的 slime/piston 标记 |
| 回退传送落点 | setback 目标位置在方块里 | `blockOffsets` 早退（§4 `shouldRun`） |
| 未加载区块 | 碰撞数据为空 → 不报相交（安全），但反向会有 | `insideUnloadedChunk()` 早退 |
| 幽灵方块 | 服务端方块与客户端镜像不一致 | `GhostBlocks.isGhostBlock(player)` 早退 |
| 世界切换 / 维度传送 | 位置包与新世界方块表不同步 | `isWorldChange()` + 服务端 ≥1.20 早退 |
| 1.8 铁砧 / 箱子 | 已知碰撞箱不同步 | `isGlitchyBlock()` 双重放行 |
| 鞘翅 / 游泳 / 爬梯 | 姿势碰撞箱切换（`Pose.FALL_FLYING`、`SWIMMING`） | 姿势切换瞬间 `boundingBox` 会整体换箱，旧箱子与新箱子形状不同。建议加 `if (player.pose != lastPose) { oldBB = newBB.copy(); return; }` |

最后一条是**本检查最需要实测验证的点**：`PlayerBaseTick.updatePlayerSize()` 会在姿势变化时整箱替换，此时 `oldBB`（旧姿势）与 `newBB`（新姿势）本来就不该有可比性。

---

## 8. 上线验证清单

1. `.\gradlew.bat build -x test --console=plain -q` 编译通过
2. `.\gradlew.bat test` 四个现有测试 + 新增几何测试全绿
3. 本地服 / 云服实测（1.8 客户端 + 1.21 客户端各一轮）：
   - 正常走路、跳跃、半砖、台阶、楼梯、游泳、爬梯、坐船、鞘翅 各 5 分钟，**零告警**
   - 手动 `/tp` 进方块内部 → 立即告警并回退
   - 活塞挤人 → 观察是否误判（若误判，按 §7 加豁免）
4. 部署时**必须删除服务器上的 `plugins/Yuki/punishments.yml` 与 `checks.yml`** 让其重新生成，否则新检查段不存在 → Phase 永远 disabled（AGENT.md:22）
5. 灰度：先把 punishments 里 Phase 的 kick 阈值调到 20 以上，观察一天 VL 分布再收紧

---

## 9. 与 Grim 原版的差异汇总

| 项 | Grim | 本方案 | 原因 |
|---|---|---|---|
| `blockOffsets` 早退 | 在 `SetbackTeleportUtil` 内部生效 | 检查内显式判断 | Yuki 的 `blockOffsets` 只影响 offset，不影响派发 |
| `oldBB` 刷新 | flag 后靠下一 tick 兜底 | 每条分支都显式刷新 | Yuki 早退分支更多，兜底不成立 |
| 1.8 glitchy 块 | 逐箱取状态 | native 标记 + 逐箱取状态 | Yuki 已有 `isOrWasNearGlitchyBlock` 预算，省一次取方块 |
| 姿势切换 | 未处理 | 建议加 `pose` 变化早退 | Yuki 的姿势碰撞箱替换更激进（`PlayerBaseTick:190`） |
| 分类 | prediction 包 | 独立 `CheckType.PHASE` | 避免被 `MoveCancelWindow` / `WorldGuardPlacePass` 静默吞掉 |
| 衰减 | `decay = 0.005` | 同 | 一次性事件语义 |
| 回退阈值 | `setback = 1` | 同 | 一次穿墙即回退 |

---

## 10. 工作量估算

| 步骤 | 文件数 | 说明 |
|---|---|---|
| 新建检查类 | 1 | `check/movement/phase/Phase.java`（约 150 行） |
| `CheckType` | 1 | 枚举 + `MOVEMENT` 数组 |
| `CheckMenu` | 1 | 一行 List 追加 |
| `CheckRegistry` | 1 | 一行 declare + 一条 import |
| 配置 | 4 | `checks/{zh,en}.yml`、`punishments/{zh,en}.yml` |
| 单测 | 1（新增） | 纯几何，不依赖 Bukkit |
| **合计** | **9 个文件** | 净增约 220 行 |

---

## 11. 已否决的方案

| 方案 | 否决理由 |
|---|---|
| 用 `PlayerMoveEvent` 判断 `block.isSolid()` | 服务端会先校正位置再抛事件，穿墙在事件里往往已经"合法"；且 1.8–1.21 的 `Location` 精度不同 |
| 用速度偏移量（`predictionComplete.getOffset() > threshold`） | 穿墙时预测是自洽的，offset 为 0，抓不到 |
| 复用 `MovementValidation` 的严格度档位 | Phase 的判据是几何相交（布尔），不是连续偏移（double），阈值表无意义 |
| 每 tick 全量扫描玩家周围方块 | `Collisions.getCollisionBoxes` 只扫 boundingBox 外扩 1 格，成本已足够低；全量扫描是纯浪费 |
