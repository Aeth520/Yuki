# 12 · 对外 API 与事件体系

Yuki 的对外接口分三层：**服务接口**（Bukkit ServicesManager）、**玩家接口**（`AntiCheatUser` / `PlayerAPI`）、**检查接口**（`AbstractCheck`）。事件体系建立在这些接口之上。

---

## 1. 服务注册

[AntiCheatAPInit](../../src/main/java/cn/aeth520/yuki/core/plugin/init/AntiCheatAPInit.java)：

```java
Bukkit.getServicesManager().register(
    AbstractAPI.class,
    PluginLoader.INSTANCE.getExternalAPI(),   // AntiCheatUtil
    Yuki.getInstance(),
    ServicePriority.Normal
);
```

第三方插件获取方式：

```java
AbstractAPI api = Bukkit.getServicesManager().load(AbstractAPI.class);
```

### AbstractAPI

[AbstractAPI.java](../../src/main/java/cn/aeth520/yuki/api/AbstractAPI.java) 定义：

| 方法 | 说明 |
|------|------|
| `getUser(Player)` | 取 `PlayerAPI`（即 `PlayerSession`），未注册返回 `null` |
| `getServerName()` / `setServerName(String)` | 服务器标识（持久化到 `database.yml` 的 `database-manager.server-name`） |
| `registerVariable(String, Function<PlayerAPI,String>)` | 注册动态占位符 |
| `registerVariable(String, String)` | 注册静态占位符 |
| `getVersion()` | 插件版本 |
| `registerFunction(String, Function<Object,Object>)` | 注册内部函数（供 `[code]` 脚本调用） |
| `getFunction(String)` | 取函数 |
| `reload()` / `reloadAsync()` | 重载 |
| `hasStarted()` | 启动状态 |
| `getAlertManager()` | 告警订阅管理器 |

实现类 [AntiCheatUtil](../../src/main/java/cn/aeth520/yuki/util/AntiCheatUtil.java) 用两张 `ConcurrentHashMap` 保存静态/动态变量，并提供 `replaceVariables(player, content, colors)` 统一渲染。

---

## 2. 玩家接口

### AntiCheatUser

[AntiCheatUser.java](../../src/main/java/cn/aeth520/yuki/api/AntiCheatUser.java) 是平台无关的玩家抽象：

| 分类 | 方法 |
|------|------|
| 身份 | `getName()`、`getUniqueId()`、`getBrand()`、`getVersionName()`、`getChannel()` |
| 延迟 | `getTransactionPing()`、`getKeepAlivePing()`、`getLastTransactionSent()`、`getLastTransactionReceived()` |
| 输入 | `getCps()`、`getLastCps()`、`getHorizontalSensitivity()`、`getVerticalSensitivity()`、`isVanillaMath()`、`calculateSensitivity()` |
| 状态 | `isTeleporting()`、`inVehicle()`、`isMoveLagging()`、`isFlyingLagging()`、`getTPS()`、`isClientACUser()` |
| 检查 | `getChecks()`、`updatePermissions()` |
| 动作 | `runSafely(Runnable)`、`mitigateDamage(String)`、`addRealTimeTask(int, Runnable)`、`addRealTimeTaskAsync(int, Runnable)` |

### PlayerAPI

[PlayerAPI.java](../../src/main/java/cn/aeth520/yuki/api/PlayerAPI.java) 追加 Bukkit 侧信息：

- `getBukkitWorldName()`
- `getBukkitWorldUID()`

> 设计意图：核心接口不依赖 Bukkit，便于将来扩展到 Velocity 等代理端。当前唯一实现是 [PlayerSession](../../src/main/java/cn/aeth520/yuki/player/PlayerSession.java#L108)，`PlayerSession implements PlayerAPI`。

---

## 3. 检查接口

### AbstractCheck

[AbstractCheck.java](../../src/main/java/cn/aeth520/yuki/api/AbstractCheck.java) 是检查的**契约**，第三方如需接入自定义检查可实现它。方法分组：

| 分组 | 方法 |
|------|------|
| 标识 | `getCheckName()`、`getDescription()`、`getConfigName()`、`getCheckType()` |
| 状态 | `getViolations()` / `setViolations()`、`getMaxVL()`、`getDecay()`、`getSetbackVL()`、`getBuffer()` |
| 开关 | `isEnabled()` / `setEnabled()`、`reload()` |
| 实验性 | `getExperimental()` |
| 性能门控 | `getMaxTps()` / `setMaxTps()`、`getMaxMspt()` / `setMaxMspt()` |
| 基础设施标记 | `isUtilityClass()` |
| 缓解策略 | `getMitigationStrategy()` / `setMitigationStrategy()` |

`isUtilityClass()` 是重要区分：返回 `true` 的类（如幽灵方块检测器、冷却补偿器）不会注册豁免权限、不进入违规统计、不出现在 GUI 检查列表。

### Check 基类

[Check.java](../../src/main/java/cn/aeth520/yuki/check/Check.java) 提供全部通用能力：

| 方法 | 作用 |
|------|------|
| `flag()` / `flagAndAlert()` / `flagAndAlert(String)` | 记录违规，可选告警 |
| `flagWithSetback()` / `flagAndAlertWithSetback()` | 记录并回弹 |
| `rewardVL()` / `rewardBufferAndVL()` | VL/缓冲累加 |
| `alert(String)` | 渲染并发送告警 |
| `setbackIfAboveSetbackVL()` / `setbackIfAboveSetbackVLGuarded(double)` | 达阈值回弹 |
| `shuffleAboveSetbackVL()` | 达阈值打乱快捷栏 |
| `shuffleHotbar()` / `resetPlayerUseItem(Player)` | 玩家侧干预 |
| `kickPlayer()` | 踢出 |
| `isAboveSetbackVl()` | 是否超过回弹阈值 |
| `isExempt(ExemptType...)` | 豁免判断（`protected`） |
| `isFlying` / `isUpdate` / `isTickPacket` / `isTickPacketIncludingNonMovement` | 包类型判断 |
| `formatOffset(double)` | 偏移格式化 |
| `getConfig()` | 该检查的 `DynamicConfig` 视图（来自 configuralize 库） |
| `clearMaxVLCache()` | 清理 maxVL 缓存 |

---

## 4. 事件体系

### 基类：YukiCancellableEvent

[YukiCancellableEvent.java](../../src/main/java/cn/aeth520/yuki/api/events/YukiCancellableEvent.java)：

- 继承 Bukkit `Event`，默认 `super(true)`（**异步**）。
- 内部持有 `Reaction reaction`，默认 `INTERRUPT_AND_REPORT`。
- `isCancelled()` ↔ `reaction != INTERRUPT_AND_REPORT`。
- `setCancelled(true)` → `IGNORE`；`setCancelled(false)` → `INTERRUPT_AND_REPORT`。
- 抽象 `getPlayer()` / `getCheck()`。

### Reaction 三态

| 值 | 记 VL | 告警 | 惩罚 |
|----|-------|------|------|
| `IGNORE` | ✗ | ✗ | ✗ |
| `INTERRUPT` | ✓ | ✗ | ✗ |
| `INTERRUPT_AND_REPORT` | ✓ | ✓ | ✓ |

对应 `shouldSkipVL()` / `shouldSkipAlert()` / `shouldSkipPunish()`。

### 事件清单

| 事件 | 字段 | 触发位置 | 是否实际触发 |
|------|------|----------|--------------|
| `FlagEvent` | `player`、`check`；只读 `violations` / `checkType` / `setback` | [Check.flag()](../../src/main/java/cn/aeth520/yuki/check/Check.java#L164-L190) | ✓ |
| `PunishEvent` | `player`、`check` | `PunishmentManager` 执行 kick/ban 前 | ✓ |
| `SetbackEvent` | `player`、`check` | `Check.setbackIfAboveSetbackVL(...)` | ✓ |
| `MitigateEvent` | `player`、`check` | `Check.shuffleHotbar()` / `resetPlayerUseItem()` 内 | ✓ |
| `PredictionEvent` | `player`、`check`、`offset` | `MovementValidation` | ✓ |
| `ServerLagEvent` | `player`、`tps`、`mspt` | —（API 预留） | ✗ |
| `GhostBlockEvent` | `player`、`check` | —（API 预留） | ✗ |
| `FreezeEvent` | `player`、`check` | —（API 预留） | ✗ |
| `PlayerRegisterEvent` | `player` | —（API 预留） | ✗ |
| `PlayerUnregisterEvent` | `player` | —（API 预留） | ✗ |
| `CheckToggleEvent` | `player`、`check`、`enabled` | 惩罚组重载时启/停检查 | ✓ |
| `CommandExecuteEvent` | `player`、`check`、`command` | 每次执行惩罚命令前 | ✓ |
| `PlayerFoundOreEvent` | `player`、`oreType`、`position` | `XRayHeuristic` | ✓ |

> 标注 ✗ 的 5 个事件已在 `api/events` 中定义并保留为扩展点，但当前代码没有 `callEvent` 调用点。接入前请先补触发。

### 事件监听示例

```java
@EventHandler
public void onFlag(FlagEvent event) {
    if (event.getCheckType() == CheckType.MOVEMENT) {
        event.setReaction(Reaction.INTERRUPT); // 只记 VL，不发告警
    }
}
```

因为事件是异步的：

- 监听器里**不要**直接调用 Bukkit 非线程安全 API。
- 需要主线程动作时用 `Bukkit.getScheduler().runTask(...)`。
- 事件处理器应快速返回，避免阻塞 Netty 线程。

---

## 5. 扩展点总表

| 扩展目标 | 接入方式 |
|----------|----------|
| 读取玩家状态 | `AbstractAPI.getUser(player)` → `PlayerAPI` |
| 注册文案变量 | `registerVariable("\\%my_var\\%", player -> ...)` |
| 监听检测结果 | 监听 `FlagEvent` / `PredictionEvent` / `SetbackEvent` |
| 拦截惩罚 | 监听 `PunishEvent` / `CommandExecuteEvent`，`setCancelled(true)` |
| 自定义存储后端 | `BackendRegistry.getInstance().register(backend)` |
| 新增检查 | 继承对应类型基类 + `@CheckData` + 在 `CheckRegistry` 登记（见 [04-check-system.md](04-check-system.md)） |
| 自定义缓解行为 | 实现 `MitigationStrategy` 映射或在惩罚命令里用 `[code]` |

---

## 6. 代码内的 API 调用

插件内部并不通过 ServicesManager 访问自己，而是直接用 `PluginLoader.INSTANCE`：

```java
PluginLoader.INSTANCE.getExternalAPI()   // AntiCheatUtil
PluginLoader.INSTANCE.getSessionRegistry()
PluginLoader.INSTANCE.getAlertManager()
```

`PluginLoader` 的字段是 `public`，`RootService` 负责注入；消费者通过 Lombok 生成的 getter 访问（`externalAPI` 字段对应 `getExternalAPI()`）。
