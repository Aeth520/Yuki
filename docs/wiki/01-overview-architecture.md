# 01 · 整体架构

## 1. 定位

Yuki 是一个 **服务端侧、数据包驱动** 的 Minecraft 反作弊插件：

- 通过 PacketEvents 在 Netty 管道上拦截客户端包与服务端包；
- 用拦截到的世界数据包重建一份「客户端视角」的方块/实体/背包镜像；
- 基于该镜像模拟客户端物理，预测合法移动轨迹，与真实移动对比；
- 用 260+ 个检查（Checks）从不同维度判定异常，并按违规等级触发告警、回退、惩罚。

它不依赖 NMS 直接 Hook（除少量反射兼容外），因此能同时跑在 Spigot/Paper 1.8–最新版本上。

## 2. 分层视图

```
┌──────────────────────────────────────────────────────────────────────────┐
│ Platform 层   Platform / BukkitPlatform                                  │
│   Java 版本校验、控制台输出、监听器注册、禁用插件                            │
├──────────────────────────────────────────────────────────────────────────┤
│ 入口层        Yuki(JavaPlugin) → Main → PluginLoader → RootService        │
│   生命周期、服务装配、InitManager 的 init/hook/stop 阶段                    │
├──────────────────────────────────────────────────────────────────────────┤
│ 功能层        ConfigManager / LangManager / FeatureManager               │
│               PunishmentManager / AlertManager / Spectate / Lag / Tick   │
│               CheckManager / CheckRegistry / SetbackTeleportUtil         │
│               ViolationDatabaseManager / DiscordWebhook / Performance     │
├──────────────────────────────────────────────────────────────────────────┤
│ 领域层        check(检查) / predictionengine(预测) / block(方块与碰撞)     │
│               entity(实体镜像) / data(玩家数据) / util.latency(延迟补偿)     │
├──────────────────────────────────────────────────────────────────────────┤
│ 基础层        protocol.nms(协议工具) / math(SIMD 向量与统计) / util(工具)   │
│               config(YAML 实现) / api(对外接口与事件)                     │
└──────────────────────────────────────────────────────────────────────────┘
```

源码包结构（`cn.aeth520.yuki`）：

| 包 | 职责 |
|----|------|
| `Yuki` / `Main` / `PluginLoader` | 插件入口、服务定位器 |
| `platform` | 宿主平台抽象与 Bukkit 实现 |
| `api` | 对外 API、事件、存储接口、枚举 |
| `functionality` | 管理器层（配置、语言、检查、惩罚、告警、存储、诊断） |
| `check` | 检查基类/注解/类型接口/`impl` 具体检查/`util` 处理器与豁免 |
| `predictionengine` | 移动预测、不确定性、流体与方块效果 |
| `block` | 区块列、碰撞数据、碰撞箱、方块放置结果 |
| `entity` | 数据包实体镜像（玩家自身、船、马、骆驼、恶魂等） |
| `data` | 玩家运行时状态：移动、传送、速度、方块快照、工具类 |
| `util.latency` | 延迟补偿：世界/实体/背包/冷却/烟花 |
| `listener` | `packets`（PacketEvents）与 `bukkit`（Bukkit 事件）入口 |
| `protocol` | `nms` 协议兼容工具与 `payload` 自定义载荷 |
| `math` | 数学工具、三角函数近似、SIMD 向量、直方图统计 |
| `command` | `/yuki` 主命令与 28 个子命令 |
| `config` | 自实现的 YAML 配置读写（供无 Bukkit 依赖场景复用） |
| `core` | 插件初始化/停止、数据库、Tickable 调度 |

## 3. 运行时结构

### 3.1 全局单例

`PluginLoader.INSTANCE` 是服务定位器（Service Locator），本身不持有状态，全部委托给 `ServiceRegistry`：

```
configManager, langManager, discordWebhookManager, featureManager,
databaseManager, externalAPI(AntiCheatUtil), alertManager,
spectateManager, lagManager, tickManager, moderationManager,
playerDataManager, initManager, geyserManager, guiManager, disable
```

任何检查/监听器通过 `PluginLoader.INSTANCE.getXxx()` 取服务，避免层层构造注入。`ServiceRegistry` 的 setter 是包内可见的，只有 `RootService` 能写；因此运行期没有任何代码可以替换掉正在使用的服务。

### 3.2 每玩家对象图

```
PlayerData (implements PlayerAPI)
├── user: PacketEvents User（通道、UUID、客户端版本）
├── checkManager: CheckManager（10 条管线的检查实例容器）
├── punishmentManager: PunishmentManager（VL→命令）
├── movementCheckRunner: MovementCheckRunner（预测入口）
├── compensatedWorld / compensatedEntities / compensatedInventory（延迟补偿镜像）
├── uncertaintyHandler / pointThreeEstimator（预测不确定性）
├── rotateProcessor / clickProcessor / packetActionProcessor（采样处理器）
├── tagManager: SyncedTags（队伍/标签同步）
├── exemptProcessor: ExemptProcessor（统一豁免判定）
├── lastInstanceManager / setbackTeleportUtil（回退与实例追踪）
└── 大量运行时状态字段（位置、速度、姿态、计时器……）
```

`PlayerDataManager` 维护 `UUID → PlayerData` 并发映射，并在玩家退出时清理。

### 3.3 数据流（高层）

```mermaid
flowchart LR
    C[客户端] -->|PacketReceive| PL[PacketEvents 监听器]
    PL --> PD[PlayerData]
    PD --> CM[CheckManager 分发]
    CM --> CHK[各检查 onPacketReceive]
    PD --> MR[MovementCheckRunner]
    MR --> PE[PredictionEngine 模拟]
    PE -->|偏移量| CHK2[PostPrediction 检查]
    CHK2 -->|flag| PM[PunishmentManager]
    PM -->|告警/命令/回退| S[服务端/玩家]
    S -->|PacketSend| PL2[PacketSend 监听器]
    PL2 --> CW[CompensatedWorld/Entities 更新]
```

## 4. 线程模型

| 线程 | 运行内容 |
|------|----------|
| **Netty I/O（PacketEvents 事件线程）** | 所有 `PacketReceiveEvent`/`PacketSendEvent` 回调、检查采样、`flag` 判定。因此所有自定义事件构造使用 `super(true)`（异步），与 `PlayerData` 的初始化线程保持一致。 |
| **主线程（Bukkit Scheduler）** | 方块/背包同步、踢人、执行命令、注册权限等需要 Bukkit API 的操作，通常通过 `Bukkit.getScheduler().runTask(...)` 切回。 |
| **异步调度线程** | 配置重载、权限刷新、Tick 统计、Discord Webhook 等。 |
| **可选 Tick 钩子** | `TickInit` 通过反射替换服务端连接列表（`HookedListWrapper`）或 Paper 的 tick-end 事件，在每 tick 末触发 `PacketEntityReplication.onEndOfTickEvent()`；失败时打印「不支持的服务器核心」。 |

关键约定：发包/惩罚这类操作不能直接在检查线程做，必须调度；读取配置走字段缓存，不在热路径重新解析 YAML。

## 5. 模块依赖关系（编译期）

```mermaid
graph TD
    Y[Yuki/Main] --> PL[PluginLoader 门面]
    PL --> RS[RootService 组装根]
    RS --> SR[ServiceRegistry 服务容器]
    PL -.读取.-> SR
    RS --> CFG[ConfigManager/LangManager/FeatureManager]
    RS --> DB[ViolationDatabaseManager]
    RS --> PM[PunishmentManager/AlertManager/Lag/Tick]
    RS --> PDM[PlayerDataManager]
    RS --> INIT[InitManager]
    INIT --> LST[listener 包]
    PDM --> PD[PlayerData]
    PD --> CM[CheckManager]
    CM --> CR[CheckRegistry]
    CR --> CHK[check 检测域]
    CHK --> PRED[predictionengine]
    CHK --> BLK[block/protocol.nms]
    CHK --> CW[util.latency 镜像]
    PRED --> CW
    PRED --> BLK
    PM --> VDB[core.database]
    VDB --> ST[api.storage]
```

依赖方向基本是「入口 → 管理器 → 领域 → 基础」，反向依赖通过 `PluginLoader` 与事件解耦。

## 6. 设计特征

1. **注解驱动注册**：检查类只写 `@CheckData`，由 `CheckRegistry` 的单一声明表决定它属于哪个处理阶段，避免运行时扫描。
2. **每玩家实例化**：检查对象按玩家创建，状态（buffer、VL、采样）天然隔离，无锁化。
3. **管线化分发**：Packet / PreVia / PrePrediction / PostPrediction / BlockPlace / BlockBreak / Position / Rotation / Vehicle 多条管线，保证 vanilla tick 顺序。
4. **镜像优先**：所有判断基于 `CompensatedWorld`/`CompensatedEntities`，而非直接读 Bukkit 世界，避免主线程与网络线程的数据竞争。
5. **心理战式惩罚**：假反作弊名、加密检查 ID、`yuki delay` 伪人工处理等是产品设计意图（详见 [09](09-punishment-alerts.md)）。
6. **强版本门控**：服务端版本与客户端版本分别判断；1.8–最新全范围都可能有真实流量。

## 7. 仓库中的非构建目录与构建输入

`settings.gradle.kts` 只包含根项目 `Yuki`，源码位于 `src/main/java`、`src/main/resources`。

仓库根目录的两个 jar 是**构建输入**（`build.gradle.kts` 用 `files(...)` 直接引用），不是运行时代码：

| 文件 | 用途 |
|------|------|
| `packetevents-spigot-2.14.0.jar` | PacketEvents 平台实现，`implementation` + relocate 进产物 |
| `ViaVersion-5.10.1-SNAPSHOT.jar` | `compileOnly`，仅编译期引用 |

`docs/wiki/` 是开发者文档。第三方反作弊产物（jar 与反编译源码）**不入库**，已在 `.gitignore` 中排除 `anticheat/`，需要时从各自的官方渠道获取。

---

下一步：[02 · 生命周期与启动流程](02-lifecycle-bootstrap.md)
