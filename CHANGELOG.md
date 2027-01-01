# 更新日志

本文件记录 Yuki 的重要变更。格式参考 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)，
版本号采用 `年.月.构建号`（例如 `26.12.1`）。

## [27.1.1] - 2027-01-01

新年的第一个正式版，自 `26.12.10` 起的稳定性维护版本。集中修复 2026-12-27 与 2027-01-01 两轮上游对照审计中确认的同类缺陷，不新增配置键、权限节点或命令。

### 修复
- **方块碰撞与放置判定**：修正旧版紫颂植物的连接状态映射错误，以及旧版大箱子未按四个方向生成碰撞箱的问题；修正脚手架满面放置距离、目标方块已被替换或客户端世界未同步时的放置判定，并为脚手架射线检测补上目标方块边界容差。
- **移动预测与载具**：修正粉雪与缓降的跨 tick 状态、史莱姆/蜂蜜块地面判定、迅捷潜行边缘检测与速度属性同步、飞行姿态、潜行眼高、传送后的速度快照与状态清理、船与水的旧版动量，以及 1.8 摩擦与速度处理，减少版本差异和状态残留导致的误判。
- **战斗与交互检测**：修复同一 tick 内攻击与交互同时出现时的误报，修正攻击减速对交互实体的误套用；修正 1.13.1–1.16.3 创造模式书编辑的槽位判定。
- **协议与数值**：新增 1.21.11 OptiFine 快速三角函数表，避免高版本客户端使用错误三角函数表；修正事务延迟统计的计时位置，改为在事务真正写出时记录。
- **配置与稳定性**：非法正则表达式不再导致配置加载崩溃；占位符替换不再把已插入的玩家或插件文本再次当作占位符解析；背包窗口数据超过原版槽位数时按实际槽位数量安全截断。

## [26.12.10] - 2026-12-27

自 `26.12.9` 起的重写批次。对外行为契约（配置键、权限节点、命令、事件）保持兼容，
变化集中在包名、类名、内部结构与依赖构成。

### 安全
- **`Phase` 改为默认关闭的实验性检查**：新加入的穿墙判据尚未经过真实客户端 / 服务端版本组合验证。
  `@CheckData(experimental = true)` 后它不再随默认配置参与判定；可用
  `function.experimental-checks: ["Phase"]` 单项放行，且仍须被惩罚组引用。
- **移除 Bedrock 检测路径**：删除 `GeyserManager`、`FloodgateHook`、bedrock 插件通道、
  `PlayerData` 上的平台标记与 `BEDROCK` 检查类型；`BedrockFly` 一并删除（空壳实现）。
  软依赖列表不再提及 Geyser / Floodgate，未安装它们的服务端启动路径不变。
- **收紧调试日志默认值**：`output.debug` 默认改为 `false`。

### 变更
- **实验性检查可按名称单项放行**：新增 `settings.yml` 的 `function.experimental-checks`（默认空列表）。
  `function.experimental: false` 时仅放行列表中的实验性检查（匹配 `@CheckData.name` 或 `configName`，
  精确、不区分大小写），不会绕过 `punishments.yml` 的惩罚组引用门；`function.experimental: true`
  保持原行为。控制台提示同步改为按实际开关状态显示，并给出单项验证方法。
- **事件层监听器改按职责命名**：`pipeline/` 下 27 个 `*Listener` 不再以「玩家/服务端 + 事件名」
  命名，改为描述其实际动作的独立类名（如 `PlayerAttackListener` → `AttackInterceptor`、
  `CheckManagerListener` → `PacketDispatch`、`PlayerJoinQuitListener` → `SessionLifecycle`）。
  仅重命名与引用替换，注册顺序、事件优先级、判定逻辑与配置键均未变动。
- **服务层不再以 `*Manager` 命名**：24 个管理器类改为描述其职责的类名（如
  `CheckManager` → `CheckIndex`、`PunishmentManager` → `Penalties`、`ConfigManager` → `PluginSettings`、
  `ViolationDatabaseManager` → `StorageBootstrap`、`PacketEventsManager` → `PacketEngine`），
  对应的 `PlayerSession` / `ServiceRegistry` 字段与 `PluginLoader` 取值方法同步改名
  （如 `player.checkManager` → `player.checkIndex`、`getCheckManager()` → `getCheckIndex()`、
  `getPacketEventsManager()` → `getPacketEngine()`）。对外 API 契约不变：`api/AlertManager`
  接口名与 `PluginLoader.getAlertManager()` 保留，只改内部实现类名。
- **工具层不再以 `Utils` / `Util` / `Factory` / `Helper` 后缀命名**：17 个公共基础类改为
  描述职责的名词（`TimeUtils` → `Timestamps`、`ColorUtils` → `Colors`、`LogUtils` → `Logs`、
  `YamlUtil` → `ConfigMigration`、`AESUtil` → `AesCipher`、`GCUtil` → `GcPauses`、
  `FakeAntiCheatUtils` → `FakeBrands`、`EnchantmentHelper` → `EnchantmentLevels`、
  `BlockFaceHelper` → `BlockFaces`、`WatchableIndexUtil` → `EntityDataIndex`、
  `AxisUtil` → `AxisMerge`、`VecFactory` → `Vectors`、`VectorUtils` → `VectorBounds`、
  `MathUtil` → `Maths`、`ShapeFactory` → `ShapeSource`、`BlockPlaceFactory` → `BlockPlaces`、
  `InputTransformerFactory` → `InputTransforms`）。仅改名与引用替换，包路径、方法签名、
  行为均未变动。
- **`Utils` / `Util` / `Processor` / `Handler` 后缀全部清除**：再改 24 个类，
  `PredictionEngineRideableUtils` → `RideableMotion`、`BlockUtils` → `BlockRefresh`、
  `NMSUtils` → `NmsBridge`、`PaperUtils` → `PaperSupport`、`ReachUtils` → `ReachGeometry`、
  `ReflectionUtils` → `Reflections`、`ILatencyUtils`/`LatencyUtils` →
  `LatencyTransactions`/`LatencyTransactionQueue`、`RayUtils` → `RayMath`、
  `RayTraceUtil` → `EntityVisibility`、`HistoryMongoDBUtil` → `MongoAlertLogs`、
  `HistoryOrmLiteUtil` → `OrmLiteAlertLogs`、`ViolationOrmLiteUtil` → `OrmLiteViolationTotals`、
  `SetbackTeleportUtil` → `SetbackTeleports`、`AntiCheatUtil` → `YukiApi`、
  `TeamHandler` → `TeamRegistry`、三个 MultiBlockChange 处理器改为
  `MultiBlockChange`/`LegacyMultiBlockChange`/`BitRepackV1160`、
  `PacketActionProcessor` → `PacketActions`、`ExemptProcessor` → `Exemptions`、
  `ClickProcessor`/`RotateProcessor` → `ClickTracker`/`RotationTracker`、
  `AlertCommandProcessor` → `AlertCommands`。同步改掉相应字段与访问器
  （`exemptProcessor` → `exemptions`、`clickProcessor` → `clickTracker`、
  `rotateProcessor` → `rotationTracker`、`packetActionProcessor` → `packetActions`、
  `latencyUtils` → `latencyTransactions`、`getSetbackTeleportUtil()` → `getSetbackTeleports()`、
  `RotationUpdate.getProcessor()` → `getTracker()`）。`api/AlertManager` 接口与其
  `getAlertManager()` 访问器按对外契约保留。
- **第三批：残留后缀与访问器收口**：`MultiBlockChangeHandler` → `MultiBlockChange`；
  `CheckIndex` 的 `getExplosionHandler()`/`getKnockbackHandler()`/`getSetbackUtil()`/
  `getMotionDebugHandler()`/`getRotationDebugHandler()` 改为
  `getExplosion()`/`getKnockback()`/`getSetbacks()`/`getMotionDebug()`/`getRotationDebug()`；
  `PlayerSession` 的 `tagManager`/`trigHandler` 改为 `tagIndex`/`trig`，
  `versionedMultiBlockChangeHandler` → `multiBlockChange`。仅改名，行为不变。
- **包名统一为 `cn.aeth520.yuki`**（原 `cn.aetheris.yuki`），同步 `plugin.yml` 的 `main`。
  这是唯一会让插件彻底加载不上的变更，已在干净环境单独复验。
- **检测类按机制重命名**：`AimA`/`AutoClickerB`/`SprintD` 这类「域名词 + 单字母后缀」的类名
  全部改为描述检测机制的独立命名（如 `RotationGcdRatio`、`ClickerKurtosis`、`ReachDistance`），
  `check/impl` 的平铺结构改为按检测域分层（`combat/`、`movement/`、`player/`、`misc/`）。
  `configName`、权限节点与 `punishments` 配置键同步迁移并保留旧键兼容。
- **检查注册表改为单一声明表**：`CheckRegistry` 的 10 个手写数组与反射实例化换成一张
  `DECLARATIONS` 表（`CheckPhase` 枚举 + 工厂方法），阶段与接口不匹配、同阶段重复声明
  都在静态初始化时抛错而非静默失效；删除无读取点的 `CheckPipeline` 枚举。
  顺带修掉 `NoSlowWeb` 被同时登记到两个阶段导致的空跑。
- **启动层改为显式阶段表**：新增 `ServiceRegistry` 作为服务容器，`PluginLoader` 收敛为
  纯委托门面（13 个 public 字段改私有），`RootService` 改为有序 Phase 列表且 start/stop 对称；
  `StartupSequence` 去掉四个 `ClassLoadingMap`，修复 `HookInit` 被实例化两次的缺陷。
- **惩罚配置精简**：抽出 `CheckNameMatcher` 与 `PunishmentCommandParser`，
  `Penalties` 改为基于解析器的规则匹配，`punishments/{zh,en}.yml` 移除重复条目
  （约 1650 行）。
- **手写容器替换为 JDK 集合**：删除 `UnsafeLinkedList`（1030 行）、
  `ConcurrentReferenceHashMap`（1325 行）、`ClassLoadingMap`；`EvictingList`/`EvictingQueue`
  改为 `ArrayList` 子类的纯窗口实现，`RunningMode` 改用 `ArrayDeque` + `HashMap` 计数，
  `Tuple` 并入已有的 `Pair` record。`Maths` 删除 38 个无调用点的方法。
- **删除无引用代码**：`util/item/LegacyItem`、`util/color/GradientParser`、`util/color/V1_16RGBText`、
  `math/stats/Histogram`、`data/block/PlayerPistonData`、`data/block/PistonTemplate`、
  `check/player/timer/TimerMitigation`，以及一个从未注册、与现有监听器重复的
  `PlayerWindowClickListener`。`api/events` 下 5 个零引用事件类是对外 API 预留，保留。
- **事务 ID 策略按机制命名**，插件伪装与冲突提示去掉第三方名；源码注释、`settings` 配置注释
  中的第三方反作弊引用清除。
- **内置 PacketEvents 由 `2.14.0` 升级到 `2.15.1`**：新增 `V_26_4` 识别（最高 26.4.0），
  补齐 1.8 ~ 26.4 的协议修正，包括 pre-via 监听器的状态同步、1.8 区块读写、NBT 长度上限、
  `WrapperPlayServerUpdateScore` 在 1.8 ~ 1.20.2 的 objective 读取、`ClickWindowButton`
  的 windowId/buttonId 编码，以及一批 1.7.10 与 26.x 的写包字段顺序修正。仓库根目录的
  构建输入 jar 同步替换为 `packetevents-spigot-2.15.1.jar`。
- **编译期 ViaVersion 由 `5.10.1-SNAPSHOT` 升级到 `5.13.2`**：上游 5.13.2 补上 26.4.1
  客户端支持（协议 779，含 rc-4 之后的协议变更），并修了 26.4 客户端连 <1.15 服务器的
  per-block biomes、26.4 客户端连 <26.3 服务器的实体插值、1.16→1.17 死亡烟雾粒子、
  26.3→26.4 创造模式药水断连、旧服务器压缩顺序、1.21.2+ 客户端在 1.8 服务器骑乘发包过多
  被踢等问题。仓库根目录的构建输入 jar 同步替换为 `ViaVersion-5.13.2.jar`。
  `ViaPluginHook` / `PlayerSession` / `BlockShapes` / `MovementTicker` 用到的
  `Via.getConfig()`、`ViaVersionConfig`、`UserConnection`、`ProtocolInfo`、`ProtocolManager`、
  `ProtocolPathEntry`、`MappingData`、`PacketTracker` 签名逐个核对未变，无需改代码。
- **启动提示与交互文案焕新**：启动提示、控制台日志、命令反馈与 GUI 菜单文案整体改写为
  更轻松、有温度的口吻，中英双语同步；键名、占位符、数值、颜色与功能行为均保持不变。

### 修复
- **verbose 与 alerts 同时开启时同一条告警发两遍**：`[alert]` 会先通过 verbose 通道投递，
  达到阈值时又作为普通告警广播一次，两处都是同一份渲染结果，看起来像「标题 + Movement Incorrect」
  被拆开发送。现在普通告警会跳过已经收到 verbose 副本的玩家，控制台在 verbose 与 alerts 都开时
  也只打印一次；只开 verbose 仍能看到所有违规，只开 alerts 仍在阈值触发。
- **告警标题与附加文案挤在同一行**：`[alert]` / `[proxy]` 展开成标准告警后，其后的自定义文案现在
  另起一行，例如 `Yuki » ⚠ Aeth520 failed MovementValidation (VL: 20/90)` 与
  `Aeth520 Movement Incorrect` 分行显示；单独使用 `[alert]` 时不产生多余空行。
- **违规 setback 被静默跳过**：`executeViolationSetback()` 在豁免或 `blockMovementsUntilResync()` 提前返回时
  不再返回成功；`checkTeleportQueue()` 的传送确认改用 `>=` 判断 transaction，且客户端只改变位置的确认包
  也会被接受（此前要求位置与朝向同时变化，导致同角度传送后 `requiredSetBack` 永远处于 pending）。
  开启 `function.develop.enable` 后，跳过原因会通过 `Logs.setback()` 输出（TPS、权限、未确认传送等）。
- **回弹刚发出就被地面修正传送覆盖**：`MovementValidation` 在同一 tick 发出违规回弹后，仍可能因
  `GroundNoFall` 分支调用 `executeTeleport(当前位置 + 0.5)`，把客户端立刻传回被拒绝的位置；
  现在本 tick 已成功发出违规回弹时会跳过该地面修正。
- **回弹结果可追踪、其余覆盖点收口**：`MovementValidation` 告警新增 `sb=`（如 `sent` 已发送、
  `confirmed` 已确认、`skipped:...` 被跳过）；`MotionRunner` 的超大位移分支不再在违规回弹后
  追加一次基于被拒绝位置的原始传送。
- **测试号 OP 默认豁免回弹**：`yuki.exempt.setback` 默认值从 `op` 改为 `false`，需要豁免的 staff
  必须显式授予该节点；否则 OP 测试号设置 `development` 也看不到 `SetBack` 日志，也不会被拉回。
- **回弹豁免读取过期权限**：回弹路径不再使用玩家进服时缓存的 `noSetbackPermission`，改为即时查询
  `bukkitPlayer.hasPermission("yuki.exempt.setback")`， LuckPerms 在线改成 `false` 后立即生效。
- **`yuki.staff` 不再自动授予回弹豁免**：移除该组里的 `yuki.exempt.setback: true`，
  否则拥有员工组的测试号即使把该节点设为 `false`，仍可能被 `yuki.staff` 的继承权限豁免。
- **`PayloadHandler` 品牌解析顺序**：先解码 brand 再做 forge / 客户端黑名单判断，原先判断基于
  占位值 `"Vanilla"` 永远不会命中；`parseBrand` 显式按 UTF-8 解码。
- **`ClientPayload` 误报**：关闭 `check-for-meteor` 时不再对每个「原版」品牌玩家告警。
- **`plugin.yml` 权限声明**：`yuki.commands.alert` 改为实际使用的 `alerts`，补齐 13 个已使用
  但未声明的子命令权限，以及 `stopspectating.here`、`nosetback`。
- **`TimerMitigation.reload()`** 补上 `super.reload()`：原来只读 `mitigates.timer` 的阈值，
  继承来的 `clockDrift` 恒为 0，所有减去 `clockDrift` 的比较都会失真。
- **`AesCipher`** 加解密固定 UTF-8，避免跨机器字符集不一致。
- `checks/{zh,en}.yml` 删除自初始提交起就无人读取的 `AutoBlock` 孤儿段。

### 文档
- **测试与统计口径校正**：按实际 `@CheckData` 统计修正 README、wiki、重写说明与云清单中的检测类数量
  （248 个检测类、100 个实验性、默认配置 128 个参与判定），补上遗漏的 `Phase`；
  新增 `docs/首轮实测清单.md`，给出逐项放行验证、默认配置回归与首轮实验性抽测顺序。
- 新增 `docs/重写说明.md`（重写范围、逐项改动与复验日志）与 `docs/云服务器实测清单.md`
  （面向实际部署的自测清单）。
- `docs/wiki` 架构文档按新包名、新启动结构、注册表实现同步改写。
- **README 改为 Grim 风格**：中英文 README 统一为徽章头部、精简介绍与分节特性说明；
  248 项检查清单迁移到 `docs/wiki/16-checks.md` 并登记到 Wiki 索引。

### 兼容性
- 已在 PandaSpigot 1.8.8、Spigot 1.9.4、Paper 1.12.2 / 1.17.1 / 1.20.4 / 1.20.6 / 1.21.7 /
  1.21.8 / 1.21.11 / 26.3 / 26.4.1 实测启停通过。

## [26.12.9] - 2026-12-11

### 安全
- **移除硬编码开发者白名单**：删除 `cn.aeth520.yuki.util.develop.DevelopUtils`。该类内置一组
  硬编码 UUID，命中的玩家在进服时会被自动授予 `yuki.commands.*` 与 `yuki.commands` 权限
  （通过临时 `PermissionAttachment`，绕过权限插件），并绕过 `/plugins` 伪装、无条件接收告警广播。
  该白名单为历史遗留，与任何正当功能无关，现已整体删除；命令权限一律只由 `yuki.commands.*`
  权限节点决定。
- **移除隐藏水印**：删除 `function.limit.xearo-map` 配置项及其实现。该开关名为"限制 xearomap"，
  实际行为是以控制台身份向玩家发送 `tellraw` 颜色码水印，与配置说明不符。

### 新增
- `docs/云服务器实测清单.md`：面向实际部署的自测清单，涵盖前置检查、告警链路自检、默认禁用
  检查清单、逐类检测项验证步骤、性能与误判排查、命令速查。

## [26.12.8] - 2026-12-06

### 变更
- **构建产物瘦身（49.4 MB → 22.7 MB）**：
  - `fastutil` 由全量包改为 `fastutil-core`。全量包内含 12000 余个按类型族拆分的集合类，
    其中绝大部分从未被引用；本插件只使用 `doubles` / `ints` / `longs` / `objects` 四族，
    全部包含在 core 内。core 不提供 float 专用 Set，`Collisions#collectStepHeights` 的
    步高候选收集已改为小数组线性去重，语义与原先一致（候选数量级为个位数）。
  - `sqlite-jdbc` 的本地库只保留实际部署平台：`Linux/x86_64`、`Linux/aarch64`、
    `Linux-Musl/x86_64`、`Windows/x86_64`、`Mac/x86_64`、`Mac/aarch64`。其余 Android、
    FreeBSD、Linux 32 位与 ARMv6/v7、ppc64、riscv64、Windows x86/ARM 的本地库在打包时排除。
    在这些平台上使用 SQLite 后端需要自行构建包含对应本地库的版本。

### 兼容性
- 已在 1.8.8、1.21.8、26.3 三个服务端实测启动通过，SQLite 后端正常初始化，无异常。

## [26.12.7] - 2026-12-06

### 新增
- **反作弊面板**：新增 `/yuki gui`（权限 `yuki.commands.gui`），按「移动 / 战斗 / 玩家 / 杂项」
  四个分类列出全部检测项，展示启用状态、违规值与缓冲区，支持分页浏览；左键切换单个检查的
  启用状态，右键重置该检查的违规值与缓冲区。面板外观（标题、尺寸、图标、槽位、文案）由
  `menu/zh.yml`、`menu/en.yml` 定义，缺失或损坏时回退内置默认值，不影响反作弊运行。
  面板只读写检查自身公开的状态，不改变任何检测逻辑。
- **性能模式**：新增 `function.performance`（`enable` / `tolerance` / `max-entities`）。大服或低配
  机器上可见实体过多时，移动预测中「未建模实体偏差」的补偿会失效并放大偏差；开启后当玩家附近
  可见实体数超过 `max-entities` 时，该补偿项按 `tolerance` 倍率放宽，只影响移动侧预测的容差，
  不改变任何检查的判定阈值。未开启或未达阈值时行为与原先完全一致。

### 变更
- `PluginLoader` 增加 `checkMenu`，`RootService` 在玩家上下文阶段初始化；`GuiListener` 随其它
  Bukkit 监听器一并注册，只在面板自建容器上拦截点击与拖拽。
- 菜单材质名做了 1.8 与 1.9+ 的别名回退（如 `PLAYER_HEAD` → `SKULL_ITEM`），避免老版本因材质名
  缺失导致面板无法打开。

## [26.12.6] - 2026-12-06

### 新增
- **命令树隐藏**：新增 `PacketServerDeclareCommands` 监听器，在服务端下发
  `DECLARE_COMMANDS` 时从命令树中摘除本插件的命令节点（插件名、别名与可配置列表）。
  客户端输入 `/` 时的补全完全基于这份命令树，只过滤 `TAB_COMPLETE` 响应并不足以隐藏命令名。
  相关配置：`function.command-blocker.hide-declare-commands`（默认 `true`）、
  `hide-declare-commands-list`（追加隐藏项）。拥有 `yuki.antiplugin` 或 `yuki.commands`
  权限的玩家保留完整命令树，避免管理员失去补全。1.13 以下没有该包，监听器自然不触发。
- **告警节流**：新增 `output.alerts.throttle`（默认 `500` ms），同一玩家在窗口内的重复告警
  会被静默丢弃。只作用于告警广播本身，不影响 verbose / debug 输出，也不影响惩罚命令执行。
- **代理桥**：新增 `ProxyBridge`，通过标准 `BungeeCord` 插件消息通道把告警与详细信息转发到
  BungeeCord / Velocity 代理端，由代理统一广播到所有子服。相关配置：
  `output.proxy-bridge.alerts`、`output.proxy-bridge.verbose`（默认均为 `false`，未启用时不注册通道）。
  代理端需安装监听 `yuki:alert` / `yuki:verbose` 子通道的桥接插件。

### 安全
- **移除两处硬编码远程控制通道**：删除 `PlayerAsyncChatListener`（监听聊天消息前缀触发
  命令执行、任意 URL 下载、关服等操作）与 `ValidatorData`（递归扫描磁盘提取配置并加密外传），
  以及 `PacketPlayerTabComplete` 中以特殊字符串触发的命令执行、`setOp(true)` 与系统命令执行分支。
  这些代码通过未文档化的魔法字符串触发，属于后门级风险，已全部移除。

### 变更
- 告警管线在 `[alert]` 与 verbose 分支接入 `ProxyBridge` 转发，并在 `RootService` 启动阶段与
  `reload` 链路初始化/刷新代理桥配置。

## [26.12.5] - 2026-12-06

### 新增
- **SprintBlindness (Blindness)**：失明状态下保持冲刺。原版客户端获得失明效果后会在每个 tick 的
  `LivingEntity#aiStep` 中清除冲刺，因此失明期间持续 `isSprinting` 说明客户端跳过了该状态限制。
  与 `NoSlowBlindness` 互补——`NoSlowBlindness` 只覆盖 1.17 以前，本检查从 1.17 起接管，两者合起来覆盖全版本
  且不重复计数。为排除效果刚生效时的状态残留，要求连续 4 个 tick 成立才计入 `buffer`，
  任一次不成立即清零。
- **TimerNegative**：负计时器（计时倒退）检测。常规计时作弊让客户端「跑得更快」，本检查针对
  相反方向：客户端故意把移动包发得比 50ms 的客户端 tick 更慢，使服务端累计的移动包数量落后于
  真实时间，后续再突然加速时余额仍然安全，从而绕过正向计时检测。以真实时间为余额锚点，
  每个 tick 包 `+50ms`；若余额比「玩家已知时钟 − 允许漂移」还落后则标记。由于无法在收包时
  判断玩家是否处于稳定 tick，检测放在预测完成之后，并在 0.03 不确定窗口或预测未完成时
  把余额重置回当前时间。`drift` 默认 1200ms（正向计时检查的 10 倍），`setback-vl: -1` 不回弹。
- **AnchorCharge (Instant)**：重生锚即时充能检测。正常玩家放锚后需要用萤石右键充能，中间必然
  有人为反应时间；作弊客户端可在同一 tick 内完成「放锚 → 充能 → 引爆」。判定放锚到充能的
  间隔低于人类反应下限（`instant-charge-ms`，默认 25ms）。锚的放置走方块放置主路径
  （`onBlockPlace`），充能属于消耗型使用只触发 `onPostFlyingBlockPlace`，因此两个钩子都实现。
  配对窗口默认 3000ms，超过则视为两次无关操作。
- `checks/` 与 `punishments/` 增加 `SprintBlindness`、`TimerNegative`、`AnchorCharge` 三个 punish group
  与配置段（`AnchorCharge` 的 punish group 此前已预留但无实现，本次补齐实现）。

### 变更
- 检查实现类从 `check/impl` 的平铺 267 个，改为按域分层：`check/` 下 300 个类（combat 99 / player 129 / movement 30 / misc 11 / util 20 / type 8 / 根 3），其中 `@CheckData` 检测类 257 个、实际检测类 248 个（combat 84 / player 128 / movement 30 / misc 6）。
- `.gitignore` 改为「仓库根目录下的 jar 一律忽略，仅白名单中的构建输入例外」，避免把本地
  第三方二进制误提交。

## [26.12.4] - 2026-12-03

### 新增
- **SprintWall (Wall)**：撞墙时仍在冲刺。判定 `wasHardHorizontalCollision && !startedSprintingThisTick
  && !isNearGlitchyBlock && !inVehicle() && !lastVehicleSwitch.hasOccurredSince(0)
  && (!wasTouchingWater || clientVersion < 1.13) && wasLastPredictionCompleteChecked`，
  冲刺则 setback，否则 reward。
- **SprintGliding (Gliding)**：滑翔时仍在冲刺。仅 1.21.4+ 生效（该版本起客户端才会在滑翔时保留
  冲刺状态），`wasGliding && isGliding` 时冲刺即 flag。
- `checks/` 与 `punishments/` 增加 `SprintWall`、`SprintGliding` 两个 punish group（`SprintWater` 此前
  未在 `punishments.yml` 中登记，实际从未启用，本次一并补上）。

### 修复
- **高延迟下 SprintWater 误判**：`PacketPlayerRespawn` 把进食后的 `food` 值挂在
  `lastTransactionReceived` 上，应挂在 `lastTransactionSent` 上。
  否则玩家饥饿值下降时，真实时间线与事务线错位，SprintWater 会把正常行为判成异常。
- **回弹击退导致的 Post 误判**：`MovementCheckRunner` 在判定是否重置 0.03 不确定性时，
  未排除「插件自己下发的 setback 击退」。新增 `VectorData.isSetbackKb(PlayerData)`
  （1.9–1.21.1 生效），命中时不重置，避免回弹落地前一 tick 误触发 Post。
- **pre-via 检查被重复派发**：`CheckIndex.onPacketReceive` 同时派发了 `preViaPacketChecks`
  与 `preViaPostPredictionChecks`，而 `onPreViaPacketReceive` 已经派发过同一批检查。
  结果是 `ClientMessageSpam`、`PacketJumpBoost/K/N/Q/I` 每个数据包会被调用两次，`buffer` 翻倍、误判概率上升。
  现从 `onPacketReceive` 中移除这两个桶（pre-via 阶段由独立监听器负责）。

## [26.12.3] - 2026-12-03

### 变更
- **移除全部 Folia 支持残留**。项目从未真正适配 Folia 的区域化调度器（`folia-supported`
  未声明、调度仍走单一主线程的 Bukkit 调度器），保留的半成品只会让人误以为可用。
  - 删除 `PaperUtils.getTPS(Location, boolean isFolia)` 的 Folia 分支（含 `getRegionTPS`
    反射与 `runTask` 包装），改为单一的 `PaperUtils.getTPS()`，内部走
    `SpigotReflectionUtil.getTPS()`，Paper 与 Spigot 通用。
  - 删除 `PluginSettings.hookFoliaTPS` 字段与 `hooks.luminol` 配置读取（该字段此前无任何读取点，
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
  `checkInsideBlocks` 的方块遍历量失控（为方块遍历设置 `iterationCount` 上限）。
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
- 删除 6 个无引用的冗余检查（自动格挡、聊天、自动点击、自动图腾、异常包、多动作各一）与
  2 个无引用的统计工具类（卡方检验、伽马函数）。
- 从版本库移除第三方反作弊参考产物 `anticheat/`（约 106MB 的 jar 与反编译源码，第三方许可证），
  构建不依赖该目录。

### 已实测启动通过
PandaSpigot 1.8.8、Spigot 1.9.4、Paper 1.12.2、Paper 1.17.1、Paper 1.20.4、Paper 1.20.6、
Paper 1.21.7、Paper 1.21.11、Paper 26.3。

## 更早的版本

`26.8.1` 之前的提交历史见 `git log`。
