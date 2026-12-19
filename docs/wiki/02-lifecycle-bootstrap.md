# 02 · 生命周期与启动流程

## 1. 入口链

```
plugin.yml (main: cn.aeth520.yuki.Yuki)
  └─ Yuki.onLoad()          // POSTWORLD，服务器世界已加载
      ├─ instance = this
      ├─ enablePlugin = false
      ├─ platform = new BukkitPlatform(this)
      ├─ packetEventsManager = new PacketEventsManager(); load()
      └─ log "PacketEvent Initialized!"
  └─ Yuki.onEnable()
      ├─ packetEventsManager.init()
      ├─ platform.checkJavaVersion()   // 低于 Java 17 → 60 tick 后禁用
      ├─ Main.start()                  // 切到主线程再装配
      ├─ registerListener(PluginLoadListener)
      └─ registerListener(ViaVersionCompatListener)
```

`onEnable` 中 `Main.start()` 实际把装配放到 Bukkit 下一个 tick：

```java
// Main.java
Bukkit.getScheduler().runTask(Yuki.getInstance(), () -> {
    PluginLoader.INSTANCE.start();
    Bukkit.getScheduler().runTaskLater(..., () -> Yuki.setEnablePlugin(true), 20L);
});
```

所以「装配完成」与「`isEnablePlugin()` 为 true」之间有 20 tick 的缓冲，所有监听器在 `CheckManagerListener` 等入口都会检查 `Yuki.isEnablePlugin()`，避免装配期处理数据包。

## 2. 服务装配：RootService

`PluginLoader.start()` → `new RootService(plugin, services).start()`，按 5 个阶段顺序执行，每个阶段是一个实现了 `RootService.Phase` 的匿名对象，启动成功后登记到 `started` 列表：

| 阶段 | 阶段对象 | 装配内容 |
|------|----------|----------|
| 1 配置/i18n | `configPhase` | `ConfigManager`、`LangManager`、`FeatureManager`（读取 features 段）、`DiscordWebhookManager`、`AESUtil.init()` |
| 2 基础设施/存储 | `infrastructurePhase` | `ViolationDatabaseManager`、`AntiCheatUtil`（对外 API 实现） |
| 3 领域服务 | `domainPhase` | `AlertManagerImpl`、`SpectateManager`、`LagManager`、`TickManager`、`ModerationManager`、`ProxyBridge.init()` |
| 4 玩家上下文 | `playerContextPhase` | `PlayerDataManager`、`GuiManager` |
| 5 运行时 | `runtimePhase` | `InitManager` → `init()` 全部初始化器 → `hook()` 全部 Hook；其 `stop()` 负责 `unHook()` + `stop()` |

阶段 4 与阶段 5 之间输出启动 logo，阶段 5 之后由 `openRuntime()` 异步延迟 10 tick 输出「AntiCheat enabled (xx ms)」。

关闭顺序是启动的逆序：`RootService.stop()` 先 `services.setDisable(true)`（此后所有 Tick/检查入口短路），再 `CrashManager.shutdown()`（看门狗不能在拆卸期间触发），然后倒序遍历 `started` 调用各阶段的 `stop()`，最后异步延迟 20 tick 取消插件所有任务并 `plugin.disablePlugin()`（踢出在线玩家并禁用插件）。

`Yuki.onDisable()` 额外做：置空单例、`HandlerList.unregisterAll(this)`、`packetEventsManager.disable()`（终止 PacketEvents）。

## 3. InitManager：初始化器注册表

`InitManager` 用三个有序 `List` 保存三类生命周期对象，执行顺序即注册顺序（不再用按类索引的 `ClassLoadingMap`，顺序因此是显式可读的）：

| 阶段 | 接口 | 注册项（按插入顺序执行） |
|------|------|--------------------------|
| `init()` | `Init` | `ExemptInit`、`LimiterInit`、`DatabaseInit`、`CommandInit`、`PacketListenerInit`、`ListenerInit`、`PluginChannelInit`、`SyncInit`、`LagTrackInit`、`FastInventoryInit`、`AntiCheatAPInit`、`TickInit`、（`AntiCheatUtil` 非空时）、（`SpectateManager` 非空时）、`ExperimentalWarnInit` |
| `hook()` / `unHook()` | `Hook` | `HookInit`（**同一个实例**，`unHook()` 逆序调用，不再重复实例化） |
| `stop()` | `Stop` | `PluginChannelTerminate`、`DatabaseTerminate`、`LagTrackTerminate`、`FastInventoryTerminate`（注册顺序，执行时逆序） |

### 3.1 关键初始化器职责

| 初始化器 | 作用 |
|----------|------|
| `ExemptInit` | 把开服时已在线的玩家标记为 `exemptUsers`（这些玩家未经过 PacketEvents 用户注册，不能检查） |
| `LimiterInit` | 限流/节流相关初始化（性能保护） |
| `DatabaseInit` | 关闭 ORMLite 日志、调用 `ViolationDatabaseManager.start()` |
| `CommandInit` | 注册 `/yuki`（别名 `yk`/`gr`）主命令 |
| `PacketListenerInit` | 注册 PacketEvents 监听器（见 [07](07-protocol-listeners.md)） |
| `ListenerInit` | 注册 Bukkit 事件监听器（见 [07](07-protocol-listeners.md)） |
| `PluginChannelInit` | 注册插件通道（含 Geyser 通道监听） |
| `SyncInit` | 启动两个 **异步每 tick** 任务：`TickManager.tickSync()` 与 `tickAsync()` |
| `LagTrackInit` | 启动延迟/卡顿追踪 |
| `FastInventoryInit` | 快速背包同步 |
| `AntiCheatAPInit` | 把 `AntiCheatUtil` 注册到 Bukkit `ServicesManager`（实现 `AbstractAPI` 接口） |
| `TickInit` | Hook 服务端 tick 末尾：反射替换连接列表或 Paper tick-end 事件 |
| `ExperimentalWarnInit` | 实验性检查启动警告 |

### 3.2 Hook 体系

`HookInit` 将 Hook 分为「必要」与「可选」：

- 必要：`PacketEventsHook`、`RegistryHook` —— 失败则禁用插件。
- 可选：`PlaceholderAPIHook`、`PaperMCHook`、`TABHook`、`MythicMobsHook`、`PayPluginHook`、`FloodgateHook`、`ViaPluginHook` —— 失败仅告警跳过。

> 注：`HookInit` 中的实例是静态单例，`PacketListenerInit`/`ListenerInit` 会通过 `HookInit.getXxxHook()` 判断是否注册对应事件监听。

## 4. Tick 调度

| 组件 | 频率 | 线程 | 内容 |
|------|------|------|------|
| `SyncInit` 注册的 `tickSync` | 每 tick | 异步 | `TickManager.currentTick++`；执行 `ResetTick`（`PacketEntityReplication.tickStartTick()`） |
| `SyncInit` 注册的 `tickAsync` | 每 tick | 异步 | `BlockDataTick`、`DataTick`、`InventoryTick` |
| `TickInit` | 每 tick 末 | 异步 | 遍历所有 `PlayerData`，调用 `PacketEntityReplication.onEndOfTickEvent()` 并记录耗时 |
| `LagManager` | 定时采样 | 异步 | TPS/MSPT/GC 暂停检测，供 `Check.canFlagOrAlert()` 使用 |
| `PerformanceMonitor` | 采样 | 异步 | 检查耗时、tick 耗时统计，供 `/yuki perf` |

`TickManager` 持有的 Tickable：

```java
syncTick:  ResetTick
asyncTick: BlockDataTick, DataTick, InventoryTick
```

## 5. 玩家加入 / 退出生命周期

加入（由 `PacketPlayerJoinQuit` 等监听触发）：

1. PacketEvents 建立 `User`；
2. `PlayerDataManager.addUser(user)` → `shouldCheck()` 判定（是否豁免、通道是否打开）；
3. 构造 `PlayerData`，其中依次创建 `CheckManager`（实例化全部检查）与 `PunishmentManager`；
4. 权限同步 `updatePermissions()`，注册 `yuki.exempt.<configName>` 等权限。

退出：

1. `PlayerDataManager.remove(user)`；
2. `AlertManagerImpl.handlePlayerQuit(uuid)` 清理告警/verbose/debug 标记；
3. `SpectateManager.onQuit(uuid)`；
4. 移除 `RotationDerivativeFlow.DEBUG_PLAYERS` 条目。

## 6. 启动失败与降级

| 场景 | 行为 |
|------|------|
| Java < 21 | 打印提示，60 tick 后自动 `disablePlugin()` |
| 必要 Hook 失败 | 打印 FATAL，立即禁用插件 |
| 可选 Hook 失败 | 仅 WARNING，功能降级 |
| 数据库驱动缺失（MongoDB） | 捕获 `NoClassDefFoundError`，提示用 `-PdbDrivers=mongodb` 重建，降级 SQLite |
| 服务端核心不支持 tick hook | 连续打印「检测到不支持的服务器核心！」 |
| 配置文件损坏 | `ConfigManager` 抛 `RuntimeException`，装配中断 |

---

下一步：[03 · 玩家数据与运行时状态](03-player-data.md)
