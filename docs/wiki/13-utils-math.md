# 13 · 工具库与数学

`util/` 与 `math/` 是 Yuki 的公共基础设施层，被检查、预测引擎、世界镜像、命令、存储共同依赖。本章按用途分组说明。

---

## 1. 数学（`math/`）

| 类 | 作用 |
|----|------|
| [MathUtil](../../src/main/java/cn/aetheris/yuki/math/MathUtil.java) | `@UtilityClass` 常量与函数：`hypot`、`radians`、`floor`、`clamp`、`EXPANDER`、`MINIMUM_DIVISOR`、log2 缓存表 |
| [VanillaMath](../../src/main/java/cn/aetheris/yuki/math/VanillaMath.java) | 原版 `sin/cos` 查表实现 |
| [OptifineFastMath](../../src/main/java/cn/aetheris/yuki/math/OptifineFastMath.java) | OptiFine 快速三角（会改变移动向量） |
| [LegacyFastMath](../../src/main/java/cn/aetheris/yuki/math/LegacyFastMath.java) | 1.8 之前的快速三角 |
| [TrigHandler](../../src/main/java/cn/aetheris/yuki/math/TrigHandler.java) | 判定玩家是否关闭原版数学：`getVanillaMathMovement` / `getShitMathMovement`，用 buffer 在两种三角间切换，对外暴露 `isVanillaMath` |
| [VectorUtils](../../src/main/java/cn/aetheris/yuki/math/VectorUtils.java) | `cutBoxToVector(...)` 把向量裁剪进碰撞箱；`clampVector(Vector3d)` 限制到世界坐标范围 |
| [GenerateBigRate](../../src/main/java/cn/aetheris/yuki/math/GenerateBigRate.java) | 大数/比率生成工具 |
| [Histogram](../../src/main/java/cn/aetheris/yuki/math/stats/Histogram.java) | 自减半直方图（移植自 Intave）：样本超限时所有桶减半，近似滑动窗口 |

### 向量体系（`math/vector/`）

```
Vector3dm                      // 对外统一向量类型（Cloneable / Serializable）
  └─ IVector                   // 向量操作接口
       ├─ CompatibleVector3    // 纯 Java 实现
       └─ SimdVector3          // jdk.incubator.vector 实现
VecFactory                     // 运行时选择实现（DoubleVectorBridge.isCanUse()）
DoubleVectorBridge             // SIMD 可用性探测与桥接
```

`Vector3dm` 的构造与运算统一走 `VecFactory`，因此同一套检查代码可以在支持 SIMD 的 JVM 上获得加速，在旧环境自动回退。

> 构建时通过 `--add-modules jdk.incubator.vector` 启用 SIMD（见 [14-build-run-deploy.md](14-build-run-deploy.md)）。

---

## 2. 延迟补偿镜像（`util/latency/`）

| 类 | 作用 |
|----|------|
| [CompensatedWorld](../../src/main/java/cn/aetheris/yuki/util/latency/CompensatedWorld.java) | 客户端世界镜像（方块、活塞、潜影盒、`blockVersion`） |
| [CompensatedEntities](../../src/main/java/cn/aetheris/yuki/util/latency/CompensatedEntities.java) | 实体镜像（位置、尺寸、载具、self） |
| [CompensatedInventory](../../src/main/java/cn/aetheris/yuki/util/latency/CompensatedInventory.java) | 背包镜像（物品、附魔、槽位） |
| [CompensatedCooldown](../../src/main/java/cn/aetheris/yuki/util/latency/CompensatedCooldown.java) | 物品冷却补偿 |
| [CompensatedFireworks](../../src/main/java/cn/aetheris/yuki/util/latency/CompensatedFireworks.java) | 烟花推进补偿 |
| `ILatencyUtils` / `LatencyUtils` | 延迟工具接口与实现 |

这些对象每个玩家一份，挂在 `PlayerData` 上（见 [03-player-data.md](03-player-data.md)）。

---

## 3. 方块与材质

| 类 | 作用 |
|----|------|
| [Materials](../../src/main/java/cn/aetheris/yuki/util/materials/Materials.java) | 跨版本材质判断（水、岩浆、蛛网、可攀爬等），是版本差异的集中封装 |
| `util/change/BlockModification` | 方块变更记录（放置/破坏/活塞） |
| `util/change/PlayerBlockHistory` | 玩家方块操作历史，供 GhostBlock/FastBreak 使用 |
| `util/ghostblock/GhostBlockUtil` | 幽灵方块判定工具 |
| `util/update/*` | 检查管线投递对象：`PositionUpdate`、`RotationUpdate`、`VehiclePositionUpdate`、`BlockPlace`、`BlockBreak`、`PredictionComplete` |

`util/update` 是 `CheckManager` 分发方法的参数类型，新增管线时应复用这些对象而不是自定义结构。

---

## 4. 集合与容器（`util/lists/`）

| 类 | 作用 |
|----|------|
| [EvictingList](../../src/main/java/cn/aetheris/yuki/util/lists/EvictingList.java) | 定量淘汰列表，同时维护 `lastAvg` / `lastVariance` |
| `EvictingQueue` | 定量淘汰队列 |
| `UnsafeLinkedList` | 无同步开销的链表基类 |
| `ListWrapper` / `HookedListWrapper` | 列表包装/钩子 |
| `CorrectingPlayerInventoryStorage` | 背包容器修正 |
| `RunningMode` | 运行模式枚举 |
| `Tuple` | 二元组 |

检查中的「最近 N 次采样」几乎都用 `EvictingList`。

---

## 5. 网络与射线

| 类 | 作用 |
|----|------|
| `util/ray/RayTraceUtil` | 射线与碰撞箱求交（Reach / 视线检查） |
| `util/ray/RayUtils` | 射线构造工具 |
| `util/ray/RayLine` | 射线线段表示 |
| `util/location/PacketLocation` | 数据包坐标 → 世界坐标 |
| `util/team/TeamHandler` / `EntityTeam` / `EntityPredicates` | 队伍关系（同队免伤/免检测） |
| `util/maps/ConcurrentReferenceHashMap` | 弱引用并发 Map |
| `util/maps/ClassLoadingMap` | 类加载期映射 |

---

## 6. 消息与文本

| 类 | 作用 |
|----|------|
| [ColorUtils](../../src/main/java/cn/aetheris/yuki/util/message/ColorUtils.java) | `&` 颜色码、十六进制 `#RRGGBB` 转换 |
| [LogUtils](../../src/main/java/cn/aetheris/yuki/util/message/LogUtils.java) | `console` / `consolePrefixed` / `setback` 等带前缀日志 |
| `util/color/GradientParser` | 渐变色解析 |
| `util/color/V1_16RGBText` | 1.16+ RGB 文本 |

`LogUtils.setback(...)` 是排查回弹问题的第一手日志来源。

---

## 7. 配置与文件

| 类 | 作用 |
|----|------|
| [YamlUtil](../../src/main/java/cn/aetheris/yuki/util/yaml/YamlUtil.java) | 配置增量合并（详见 [08-config-i18n.md](08-config-i18n.md)） |
| `config/*` | 内置的 Bukkit 风格 YAML 实现（`YamlConfiguration`、`MemorySection`、序列化） |

`config/` 是 Yuki 自带的 YAML 库拷贝，避免与服务器端的 Bukkit 配置实现产生版本冲突。

---

## 8. 背包与菜单

| 类 | 作用 |
|----|------|
| `util/inventory/Inventory` | 数据包层背包抽象 |
| `util/inventory/InventoryStorage` | 背包槽位存储 |
| `util/inventory/ClickAction` | 点击动作枚举 |
| `util/inventory/EquipmentType` / `slot/*` | 装备槽位 |
| `util/inventory/menu/*` | 容器菜单：`BasicInventoryMenu`、`HopperMenu`、`DispenserMenu`、`MenuType`、`AbstractContainerMenu` |

> 仓库中的 `menu/` 顶层目录为空；实际 GUI 基础设施在 `util/inventory/menu`，业务侧通过 `visual` 检查（`MetaDataHider`、`EquipmentHider`）输出。

---

## 9. 物品行为

| 类 | 作用 |
|----|------|
| `util/item/ItemBehaviour` | 物品行为抽象（使用时长、冷却、释放） |
| `util/item/ItemBehaviourRegistry` | 注册表 |
| `TridentItem` / `AlwaysUseItem` / `LegacyItem` / `UnsupportedItem` | 具体实现 |

这些类用于 NoSlow、AutoBlock、Trident 等检查判断「玩家是否真的在使用物品」。

---

## 10. 诊断与运维

| 类 | 作用 |
|----|------|
| [DiagnosticDump](../../src/main/java/cn/aetheris/yuki/util/dump/DiagnosticDump.java) | `/yuki dump` 生成 JSON 诊断包 |
| `util/gc/GCUtil` | GC 暂停探测（供 `LagManager` 使用） |
| `util/develop/DevelopUtils` | 开发者判定与调试开关 |
| `util/fake/FakeAntiCheatUtils` | 随机伪反作弊名/颜色/随机串 |
| `util/encrypt/AESUtil` | `%special_random_string%` 加密 |
| `util/time/TimeUtils` / `Watch` | 计时与秒表 |
| `util/graphing/GraphUtil` | 控制台图表 |
| `platform/*` | `Platform` 与 `BukkitPlatform`（Java 版本校验、调度抽象） |

> `util/bukkit/*`（`Injector`、`CompatibleChannelInjector`、`ForkedSpigotPacketEventsAPI`）
> 曾是自研的 Netty 通道注入层，用于在分叉服务端上替换 PacketEvents 的注入器。
> 现已统一由 PacketEvents 自身的 `SpigotPacketEventsBuilder` 完成注入，这三个类全仓无引用，
> 属于死代码，已在 26.12.1 之后删除。需要自定义注入时请参考
> [`functionality/PacketEventsManager`](../../src/main/java/cn/aetheris/yuki/functionality/PacketEventsManager.java)。

`BukkitPlatform.checkJavaVersion()` 在启动早期强制要求 Java 17+，不满足则拒绝加载。

---

## 11. 使用约定

1. **不要重复实现已有工具**：颜色、日志、向量、碰撞箱、YAML 都已有实现。
2. **数学走 `MathUtil`**：`clamp`、`radians`、`hypot` 等避免手写误差。
3. **向量优先 `Vector3dm`**：自动获得 SIMD 加速；与 PacketEvents 的 `Vector3d` 转换在边界处进行。
4. **历史采样用 `EvictingList`**：带均值/方差，适合统计类检查（Aim、AutoClicker）。
5. **日志用 `LogUtils`**：统一前缀，方便 `/yuki dump` 与日志分析。
6. **材质判断用 `Materials`**：内部已处理 1.8–1.21 的注册名差异。
