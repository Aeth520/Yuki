# 06 · 世界、方块与碰撞

## 1. 世界镜像：`CompensatedWorld`

源码：[CompensatedWorld.java](../../src/main/java/cn/aetheris/yuki/util/latency/CompensatedWorld.java)（589 行）

Yuki 不直接读 Bukkit 世界（主线程、可能滞后），而是从**服务端发给客户端的数据包**重建世界：

| 成员 | 说明 |
|------|------|
| `blockVersion` | 服务端版本对应的 `ClientVersion`，用于解析 `WrappedBlockState`（跨版本统一） |
| `chunks: Long2ObjectMap<Column>` | 区块列缓存，key 为区块坐标打包的 long |
| `activePistons` / `openShulkerBoxes` | 活塞与潜影盒的动态状态 |
| `minHeight` / `maxHeight` | 维度高度范围（1.18+ 可为负） |

主要能力（被预测与检查调用）：

- 读取方块状态：`getBlockState(x, y, z)`、流体高度 `getWaterFluidLevelAt(...)`；
- 区块命中/加载：`isChunkLoaded`、`insideUnloadedChunk` 判定；
- 预测沙盒：`startPredicting()` / `stopPredicting(wrapper)` 包裹一次放置/使用物品的重放；
- 动态 tick：`tickOpenable`（门/活板门/栅栏门）、`tickPlayerInPistonPushingArea`、潜影盒；
- 方块修改历史：与 `util.change.PlayerBlockHistory` 协作记录「谁在何时改了哪个方块」，用于 GhostBlock / 回退。

### 1.1 区块列 `Column`

[Column.java](../../src/main/java/cn/aetheris/yuki/block/chunk/Column.java)：`x`、`z`、`BaseChunk[16]`、`transaction`，`mergeChunks` 支持增量更新（1.16 之前的分段更新）。

区块数据来源由三个世界读取器按服务端版本选择：

| 监听器 | 条件 |
|--------|------|
| `PacketWorldReaderEight` | ≤ 1.8.8 |
| `BasePacketWorldReader` | 1.9 – 1.17 |
| `PacketWorldReaderEighteen` | ≥ 1.18 |

多方块变更（MultiBlockChange）另有三个处理器：`LegacyMultiBlockChangeHandler`、`V1160MultiBlockChangeRepackHandler`、`VersionedMultiBlockChangeHandler`。

## 2. 碰撞系统（`block.collision`）

### 2.1 `CollisionData`（核心枚举）

[CollisionData.java](../../src/main/java/cn/aetheris/yuki/block/collision/CollisionData.java) 是 968 行的枚举，实现 `CollisionFactory`，为每种方块返回碰撞箱：

```java
public enum CollisionData implements CollisionFactory {
    VINE((player, version, block, x, y, z) -> { ... }),
    ...
}
```

特点：

- 用 16 分之一单位的 `HexCollisionBox` 描述原版碰撞精度；
- 处理连接状态（栅栏/墙/玻璃板）、朝向（门/楼梯/活板门）、含水（waterlogged）；
- 兼容旧版（1.8 的 `FENCE`/`GATE` 与现代扁平化方块名），配合 `Materials` 双写。

### 2.2 碰撞箱数据类型（`block.collision.datatypes`）

| 类 | 说明 |
|----|------|
| `SimpleCollisionBox` | AABB 包围盒（最常用） |
| `ComplexCollisionBox` | 多个 AABB 组合 |
| `DynamicCollisionBox` | 运行时动态生成 |
| `OffsetCollisionBox` / `HexOffsetCollisionBox` | 偏移修正 |
| `HexCollisionBox` | 1/16 精度 |
| `NoCollisionBox` | 空碰撞 |
| `BoundingBox` / `CollisionBox` | 接口/基类 |
| `CollisionFactory` / `HitBoxFactory` | 工厂接口 |

### 2.3 动态方块处理

| 目录 | 类 |
|------|----|
| `blocks` | `DoorHandler`、`TrapDoorHandler`、`DynamicStair`、`DynamicChest`、`DynamicChorusPlant`、`PistonBaseCollision`、`PistonHeadCollision` |
| `blocks.connecting` | `DynamicCollisionFence`、`DynamicCollisionPane`、`DynamicCollisionWall`（碰撞）与对应 `DynamicHitbox*`（命中箱） |

连接类方块依赖邻居状态，必须在每次查询时按当前世界计算，不能缓存单一方块状态。

### 2.4 `HitboxData`

[HitboxData.java](../../src/main/java/cn/aetheris/yuki/block/collision/HitboxData.java)（614 行）负责「射线命中箱」——与碰撞箱不同，它决定玩家点击/破坏时是否命中（例如草、台阶、栅栏的连接形状）。

### 2.5 射线与轴辅助

`RaycastData`、`AxisSelect`、`AxisUtil` 提供射线-包围盒求交与轴选择（用于 Reach / WorldRayTrace）。

## 3. 方块放置与破坏

### 3.1 放置

| 类 | 作用 |
|----|------|
| `BlockPlace`（[util/update](../../src/main/java/cn/aetheris/yuki/util/update/BlockPlace.java)，580 行） | 一次放置的完整描述：玩家、手、位置、面、物品、命中数据、sequence、是否替换点击、inside 标记 |
| `BlockPlaceResult` | 放置结果（是否成功、实际放置状态、取消原因） |
| `BlockPlaceFactory` | 按物品类型构造放置结果 |
| `ConsumesBlockPlace` | 标记「消耗放置事件」的检查接口 |
| `BlockPlaceSnapshot` | 延迟重放快照（`handleQueuedPlaces` 使用） |

放置流程（简化）：

```
客户端 PLACE 包
  → 记录 BlockPlaceSnapshot（无延迟时不排队）
  → CompensatedWorld.startPredicting()
  → BlockPlaceFactory 计算放置结果
  → 更新背包/世界镜像
  → CompensatedWorld.stopPredicting()
  → checkManager.onBlockPlace / onPostFlyingBlockPlace
```

### 3.2 破坏

| 类 | 作用 |
|----|------|
| `BlockBreak` | 破坏描述（位置、面、物品、sequence） |
| `BlockBreakSpeed`（protocol.nms） | 计算原版破坏速度（工具/附魔/状态） |
| `queuedBreaks` | 破坏包延迟重放队列 |

### 3.3 方块历史

`util.change.PlayerBlockHistory` + `BlockModification` 记录玩家对世界的修改，供：

- GhostBlock 检测（客户端认为有块、服务端已无）；
- 回退时恢复正确状态；
- 视觉缓解（`MetaDataHider`/`EquipmentHider`）。

## 4. 材料与旧版兼容：`Materials`

[Material.java 所在的 util/materials/Materials.java](../../src/main/java/cn/aetheris/yuki/util/materials/Materials.java)

- 维护新旧材质名映射（`FENCE` ↔ `OAK_FENCE` 等）；
- 提供 `isPlaceableWaterBucket`、`transformBucketMaterial` 等判断；
- 读取配置中的材质列表时，遇到当前版本不认识的条目**只警告一次并跳过**，不抛异常。

> 硬约束：配置里的材质列表必须新旧双写（见根目录 `AGENT.md`），代码内部优先使用 PacketEvents `StateTypes` 做跨版本抽象。

## 5. 协议兼容工具（`protocol.nms`）

| 类 | 作用 |
|----|------|
| `Collisions` | 碰撞查询、`maybeBackOffFromEdge`、实体碰撞、液体判定 |
| `GetBoundingBox` | 玩家/实体包围盒构造（含姿态、缩放、1.13 0.6 特殊盒） |
| `BoundingBoxSize` | 实体尺寸/骑乘偏移 |
| `WorldRayTrace` / `Ray` | 世界射线追踪 |
| `ReachUtils` | 攻击距离插值 |
| `BlockProperties` / `BlockUtils` | 方块属性（摩擦、速度影响、硬度） |
| `BlockBreakSpeed` | 破坏耗时 |
| `JumpPower` | 跳跃初速度（版本相关） |
| `Riptide` | 激流三叉戟 |
| `Dripstone` / `FluidTypeFlowing` / `FluidFallingAdjustedMovement` | 滴水石/流体流动 |
| `MainSupportingBlockPosFinder` | 主支撑方块 |
| `NMSUtils` | NMS 反射调用（重置使用物品等） |
| `PaperUtils` | Paper 专属 API（tick-end 事件） |
| `ReflectionUtils` / `WatchableIndexUtil` / `CheckIfChunksLoaded` | 反射与版本差异 |
| `Cluster` | 方块簇/标签辅助 |

这些类不直接依赖 NMS 类名，而是用 PacketEvents + 反射在运行时选择实现。

## 6. 实体镜像（`entity`）

客户端看到的实体由 `CompensatedEntities` 维护，`PacketEntity` 家族负责尺寸、位置插值、骑乘：

| 类 | 说明 |
|----|------|
| `PacketEntity` | 基类：实体 ID、类型、位置、包围盒、骑乘、死亡、尺寸 |
| `PacketEntitySelf` | 玩家自身（额外属性、姿态、食物、生命） |
| `PacketEntityRideable` / `PacketEntityHorse` / `PacketEntityStrider` / `PacketEntityCamel` / `PacketEntityHappyGhast` | 载具 |
| `PacketEntityShulker` / `PacketEntityGuardian` / `PacketEntityArmorStand` / `PacketEntityPainting` / `PacketEntityHook` | 特殊碰撞/尺寸 |
| `PacketEntitySizeable` / `PacketEntityUnHittable` / `PacketEntityTrackYaw` | 尺寸/不可击中/追踪朝向 |
| `TypedPacketEntity` | 类型包装 |
| `entity.attribute.ValuedAttribute` | 属性（移速、缩放、重力等） |
| `entity.tag.SyncedTag` / `SyncedTags` | 队伍/标签同步（用于队伍免伤判定） |

末影龙是特例：`listener/packets/dragon/*` 把龙拆为 `PacketEntityEnderDragon` + 多个 `PacketEntityEnderDragonPart`，因为其命中箱由多个部件组成。

## 7. 更新事件对象（`util/update`）

| 类 | 说明 |
|----|------|
| `PositionUpdate` | 位置更新（含传送数据、onGround、hasLook） |
| `RotationUpdate` | 朝向更新（yaw/pitch 及 delta） |
| `VehiclePositionUpdate` | 载具位置更新 |
| `BlockPlace` / `BlockBreak` | 放置/破坏描述 |
| `PredictionComplete` | 预测完成结果（偏移、位置、传送标志、是否需要 setback） |

这些对象在监听器/预测引擎中创建，传给 `CheckManager` 分发到对应管线。

## 8. 关键约定

1. **`CompensatedWorld` 构造必须传 `blockVersion`**，不可为 null，否则跨版本方块解析失败。
2. **`Location.add()` 会原地修改自身**：连续探测多方块时用 `clone().add(...)`。
3. **区块更新**使用服务端版本 → 客户端版本映射，不能混用。
4. **1.8 的方块 ID/材质**与现代扁平化名称差异大，所有判断走 `StateTypes`/`Materials` 抽象。

---

下一步：[07 · 数据包与事件入口](07-protocol-listeners.md)
