# 09 · 违规处理：惩罚、告警与缓解

当检查判定玩家违规时，最终会进入「**记录 VL → 渲染告警 → 匹配惩罚组 → 执行动作**」的链路。本章覆盖该链路上的全部组件。

---

## 1. 从 flag 到执行

```
Check.flag(...)
  ├─ canFlagOrAlert(...)       // 豁免、实验性、服务器卡顿判断
  ├─ new FlagEvent(...)        // 异步事件，可修改 Reaction
  ├─ Reaction 三态
  │    ├─ IGNORE                → 不记 VL、不告警、不惩罚
  │    ├─ INTERRUPT             → 记 VL，不告警、不惩罚
  │    └─ INTERRUPT_AND_REPORT  → 正常流程（默认）
  ├─ VL 累加（含上限、衰减、setback-vl 判定）
  ├─ penalties.handleViolation(check)           // 写 ViolationTracker
  └─ penalties.handleAlert(player, verbose, check, info...)
```

`Reaction` 定义在 [Reaction.java](../../src/main/java/cn/aeth520/yuki/api/events/Reaction.java)，与 `YukiCancellableEvent` 的 `setCancelled` 兼容：

| 调用 | 结果 |
|------|------|
| `setCancelled(true)` | `Reaction.IGNORE` |
| `setCancelled(false)` | `Reaction.INTERRUPT_AND_REPORT` |
| `setReaction(INTERRUPT)` | 只记 VL |

事件默认异步（`super(true)`），监听器不得阻塞或调用非线程安全 API。

---

## 2. 违规计数：ViolationTracker

[ViolationTracker.java](../../src/main/java/cn/aeth520/yuki/runtime/ViolationTracker.java) 是**每玩家一份**的内存计数器。

```
ViolationTracker
  └─ List<PunishGroup> groups
       ├─ List<AbstractCheck> checks        // 该组包含的检查
       ├─ List<ParsedCommand> commands      // 阈值 + 间隔 + 命令
       └─ Map<Long, Check> violations       // 时间戳 → 检查（用于过期清理）
```

关键行为：

- `handleViolation(check)`：把当前时间戳与该检查放入组内，并删除超过 `removeViolationsAfter` 的旧记录。
  `removeViolationsAfter` 单位为秒，构造 `ViolationTracker.PunishGroup` 时转成毫秒。
- `getViolations(group, check)`：通过遍历值找到该检查当前 VL（`Check.getViolations()`），找不到返回 0。
- `ViolationTracker.ParsedCommand`：`threshold`（首次触发 VL）、`interval`（之后每多少 VL 再触发）、`command`、`executeCount`。
  间隔判定：`interval == 0 ? executeCount == 0 : vl % interval == 0`。

---

## 3. 惩罚配置与加载

[Penalties.reload()](../../src/main/java/cn/aeth520/yuki/runtime/Penalties.java#L48-L110) 从 `Punishments` 读取惩罚组：

```yaml
Punishments:
  MovementValidation:
    remove-violations-after: 150     # 秒
    checks:
      - "MovementValidation"
    commands:
      - "20:10 [alert] &f%player% &3Movement Incorrect"
      - "30:5 [save]"
      - "60:10 yuki mitigate %player% damage"
      - "90:0 yuki delay %random_int% kick %player% ..."
```

### 字段语义

| 字段 | 含义 |
|------|------|
| `remove-violations-after` | VL 记录保留时长（秒），默认 300 |
| `checks` | 该组关联的检查名；`!前缀` 表示反向移除 |
| `commands` | `阈值:间隔 命令`，间隔 0 表示只执行一次 |

### checks 匹配实现

匹配逻辑集中在 `runtime/CheckNameMatcher.java`，`Penalties` 与 `Check.getMaxVLFromConfig()` 共用同一套语义。

代码对每个 `checks` 条目：

1. `trim()`；若以 `!` 开头则标记为排除并去掉前缀；若以 `$` 开头则标记为精确匹配并去掉前缀；否则若以 `*` 结尾则剥掉 `*`（前缀通配）。
2. 转小写，与每个检查的 **`configName` 和 `name`（显示名）两者逐一比较**：精确模式用 `equals`，否则用 `startsWith`。任一命中即算命中。
3. 按条目顺序累加：命中则 `included = !negated`（**后写的覆盖先写的**，所以先 `- "Movement*"` 再 `- "!MovementA"` 可以排除单个检查）。
4. `isUtilityClass()` 的检查（handler/processor 之类）**永远不参与匹配**。
5. 命中的检查若 `enabled == false` 会被**自动启用**，并触发 `CheckToggleEvent`。

示例：`- "Reach"` 前缀启用 `ReachDistance~E`；`- "TimerBalance"` 会连带命中 `TimerExploit (Exploit)`（因为 `TimerExploit`.startsWith(`TimerBalance`)），要只要前者就写 `- "$TimerBalance"`。

`getMaxVLFromConfig()` 用同一 matcher 判定「该检查属于哪些组」，因此 `!` 否定组不会给检查赋 `maxVL`。

加载失败时打印 `&cPunishment.yml Error`，不会让插件崩溃。

### 重载时的检查开关

`reload()` 前先 `disableAllChecks()`（逐个 `setEnabled(false)` + `CheckToggleEvent`），再按新组重新启用命中的检查。因此**惩罚组就是检查的启用清单**：不在任何组的检查默认关闭。

---

## 4. 告警渲染与命令执行

[Penalties.handleAlert(...)](../../src/main/java/cn/aeth520/yuki/runtime/Penalties.java#L141-L195)：

1. 取 `output.alerts.format.normal` 作为告警模板。
2. 遍历所有 `ViolationTracker.PunishGroup`，命中当前检查后取 VL。
3. 遍历该组 `ViolationTracker.ParsedCommand`：
   - 用 `AlertCommands` 替换占位符，得到最终命令文本 `cmd`。
   - `[alert]` / `[proxy]` 会展开成标准告警标题；写在标签后的自定义文案自动另起一行，
     不再和 `failed <检查> (VL: ...)` 标题挤在同一行。
   - 构造 `TextComponent`：悬停显示 `output.hover` 渲染结果，点击执行 `commands.action`（默认观察玩家）。
4. **详细模式**：若命令是 `[alert]` 且存在 verbose 订阅者，把消息发给开发者/订阅者；`output.verbose.console` 为真时同时输出控制台。verbose 会收到每次违规的渲染结果；达到阈值后普通 `[alert]` 不再向已收到 verbose 副本的玩家重发，控制台也不会重复打印。
5. **阈值判定**：`vl >= threshold` 且满足间隔条件时触发 `CommandExecuteEvent`；被取消则跳过。
6. `[code] ` 前缀走 QLExpress 脚本，其余走标准动作。

### 标准动作表

| 动作 | 行为 | 实现位置 |
|------|------|----------|
| `[alert]` | 异步发给订阅者；`output.alerts.console` 为真时写控制台；受 `output.alerts.throttle`（默认 500ms）节流；启用 `output.proxy-bridge.alerts` 时经 `ProxyBridge` 转发到代理端 | `executeStandardCommand` |
| `[save]` | 调用 `AlertLogStore.logAlertSync(...)` 落库 | 同上 |
| `[setback]` | `getSetbackTeleports().executeNonSimulatingSetback()`（受 `yuki.exempt.setback` 豁免） | 同上 |
| `[shuffle]` | `check.shuffleHotbar()` 打乱快捷栏 | 同上 |
| `[reset-use]` | `check.resetPlayerUseItem(player)` | 同上 |
| `[close-inventory]` | `player.getUser().closeInventory()` | 同上 |
| `[kick]` | `ModerationActions.kick(player, reason)` | `executeExtendedCommand` |
| `[ban]` | `ModerationActions.ban(name, reason, duration)` | 同上 |
| `[banip]` | `ModerationActions.banIp(ip, reason, duration)` | 同上 |
| `[warn]` | `ModerationActions.warn(player, msg)` | 同上 |
| `[code] <script>` | QLExpress 执行脚本 | `executeCodeCommand` |
| 其他 | 主线程 `Bukkit.dispatchCommand(console, cmd)` | 默认分支 |

### 任意命令的伪装处理

默认分支还会：

- 用 `FakeBrands.getRandomName()` 生成伪反作弊名与主题色，替换 `%anticheat%` / `%anticheat_color%`。
- `%special_random_string%` 用 `AesCipher.encrypt(random + "_" + configName)` 生成。
- `%yuki_placeholder_<key>%` 展开可能是多行，按行逐条 dispatch。
- `function.fix-duplicate-command-punish` 为真且玩家已被标记 `punish` 时，不再重复执行。
- 命令含 `ban` / `banip` / `kick` 时，触发 `PunishEvent`（可取消）；`function.kick-broadcast` 为真时广播 `broadcast` 文案，`function.kick-strike-lightning-effect` 为真时落雷特效。

### 占位符

| 占位符 | 来源 |
|--------|------|
| `%check_name%` `%vl%` `%max_vl%` `%add%` `%description%` `%verbose%` `%exp%` | 检查状态 |
| `%player%` `%uuid%` `%world%` `%cps%` `%last_cps%` | PlayerSession |
| `%transaction_ping%` `%keepalive_ping%` `%mix_ping%` | 延迟数据 |
| `%tps%` `%fast_math%` | 服务器/客户端状态 |
| `%random_int%` `%random_string%` `%anticheat%` `%anticheat_color%` `%special_random_string%` | 随机伪装 |
| `%server%` | `YukiApi.getServerName()` |
| `%yuki_placeholder_<key>%` | `function.placeholder.<key>` |

---

## 5. 告警订阅：AlertPreferences

[AlertPreferences.java](../../src/main/java/cn/aeth520/yuki/runtime/AlertPreferences.java) 维护多组 UUID 集合：

| 集合 | 开关方法 | 作用 |
|------|----------|------|
| alerts | `toggleAlerts(uuid)` | 接收普通告警 |
| verbose | `toggleVerbose(uuid)` | 接收详细数据 |
| debug | `toggleDebug(uuid)` | 调试输出 |
| packet-cancel debug | `togglePacketCancelDebug(uuid)` | 包取消日志 |
| sync debug | `toggleSyncDebug(uuid)` | 同步日志 |
| mitigate debug | `toggleMitigateDebug(uuid)` | 缓解日志 |
| setback debug | `toggleSetbackDebug(uuid)` | 回弹日志 |

`hasAlertsEnabled` / `hasVerboseEnabled` / `debugEnabled` 等为读取入口。输出完全由权限节点与
`/yuki alerts`、`/yuki verbose` 等命令的开关状态决定，不存在按玩家身份默认放行的通道。

---

## 6. 缓解（Mitigate）

缓解是「不依赖惩罚阈值、由检查主动降低作弊收益」的机制，开关集中在 `settings.yml` 的 `mitigates.*`，并由 [PluginSettings](../../src/main/java/cn/aeth520/yuki/runtime/PluginSettings.java#L142-L169) 缓存为 `mitigate*` 字段：

| 分组 | 键 | 行为 |
|------|----|------|
| 攻击 | `mitigates.attack.use-item` / `reduce-damage` | 攻击时限制使用物品 / 降低伤害 |
| 无减速 | `mitigates.no-slow.*` | 普通/背包/丢弃/换槽场景恢复减速 |
| 无效破坏 | `mitigates.invalid-break.enable` | 取消无效破坏 |
| 位置 | `mitigates.invalid-pos.*` | 伪造/传送/非法位置修正 |
| 鞘翅 | `mitigates.elyra.*` `mitigates.elytra.ghost` | 幽灵鞘翅、动作、地面、疾跑限制 |
| 三叉戟 | `mitigates.trident.*` | riptiding、使用次数限制 |
| 击退 | `mitigates.velocity.*` | 非法/跳跃击退修正 |
| 视觉 | `mitigates.visual.*` | 装备/元数据隐藏 |
| 其他 | `mitigates.auto-totem` / `mitigates.inventory` | 自动图腾、背包限制 |

检查级的缓解强度由 [MitigationStrategy](../../src/main/java/cn/aeth520/yuki/api/enums/MitigationStrategy.java) 控制：

| 策略 | setback | shuffle | reset-use |
|------|---------|---------|-----------|
| `AGGRESSIVE` | ✓ | ✓ | ✓ |
| `CAREFUL` | ✓ | ✓ | ✗ |
| `LENIENT` | ✓ | ✗ | ✗ |
| `SILENT` | ✗ | ✗ | ✗ |

`/yuki mitigate <player> <type>` 可手动对玩家执行缓解，权限 `yuki.commands.mitigate.<type>`。

---

## 7. 封禁与踢出：ModerationActions

[ModerationActions.java](../../src/main/java/cn/aeth520/yuki/runtime/moderation/ModerationActions.java) 封装 Bukkit 封禁 API，全部在主线程执行：

| 方法 | 行为 |
|------|------|
| `kick(player, reason)` | 主线程 `kickPlayer` |
| `ban(name, reason, duration)` | `BanList.Type.NAME.addBan`，在线则同时踢出 |
| `banIp(ip, reason, duration)` | `BanList.Type.IP.addBan`，踢出同 IP 在线玩家 |
| `warn(player, message)` | 发送提示 |
| `unban` / `unbanIp` | `pardon` |

时长格式：`30s` `10m` `2h` `7d` `2w` `3M` `1y`，可用 `permanent` / `perm` / `-1` 表示永久。

---

## 8. 服务器卡顿：LagProbe

[LagProbe.java](../../src/main/java/cn/aeth520/yuki/runtime/LagProbe.java) 由 `LagTrackInit` 启动，周期性记录 tick 延迟与 GC 暂停：

| 方法 | 说明 |
|------|------|
| `isLagging()` / `isLagging(now)` | 当前是否卡顿 |
| `getLaggingTime(now)` / `getLaggingTime2()` | 卡顿时长 |
| `getGCPauseTime()` | GC 暂停时长 |

检查在 `canFlagOrAlert` 阶段会参考卡顿状态，避免服务器卡顿时误判（参见 [04-check-system.md](04-check-system.md)）。

阈值由 `function.lag-track.tick`（默认 50ms）控制；`function.lag-track.setback` 决定卡顿时是否仍回弹。

---

## 9. 调试与性能

| 组件 | 作用 |
|------|------|
| [DebugOutput](../../src/main/java/cn/aeth520/yuki/runtime/DebugOutput.java) | 静态 `Map<Integer, StringBuilder> flags`，按 flag 标识收集预测调试文本；`onPredictionComplete` 写入 |
| [PerformanceMonitor](../../src/main/java/cn/aeth520/yuki/runtime/PerformanceMonitor.java) | `recordCheckTime(name, nanos)` / `recordTickTime(nanos)`；输出 `TickStats`（平均/最大/最小/P95）与 `CheckStats`（总耗时、次数、均值、最大），`/yuki perf` 展示最慢检查 |
| [SpectateSessions](../../src/main/java/cn/aeth520/yuki/runtime/SpectateSessions.java) | 旁观模式：隐藏目标对其他人的可见性，退出时恢复位置 |
| [DiscordWebhook](../../src/main/java/cn/aeth520/yuki/runtime/DiscordWebhook.java) | 异步 POST 到 `discord.webhook-url`，5s 超时；`/yuki discordtest` 验证配置 |

配置键：`discord.enabled`、`discord.webhook-url`、`discord.username`、`discord.avatar-url`。

---

## 10. 调参建议

- 想「只观察不处理」：把组内命令改成只有 `[alert]` / `[save]`，或把检查的 `MitigationStrategy` 设为 `SILENT`。
- 想「降低误判」：提高 `threshold`、调大 `decay`、缩短 `remove-violations-after`，并确认组内 `checks` 没有误纳入无关检查（默认前缀匹配会连带同前缀检查，需要精确时写 `$名字`）。
- 想「加重处罚」：在组内增加 `90:0 [kick]` 一类命令；`[code]` 适合做条件分支。
- 修改后执行 `/yuki reload` 即可生效（会重建所有玩家的 `ViolationTracker.PunishGroup` 并重置检查开关）。
