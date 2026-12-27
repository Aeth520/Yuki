# 08 · 配置与多语言

Yuki 的配置体系建立在 **Configuralize（`github.scarsz.configuralize`）** 之上：把插件 jar 内的默认 YAML 资源与服务器数据目录中的用户配置合并，并按语言选择资源文件。

---

## 1. 配置管理器

[PluginSettings.java](../../src/main/java/cn/aeth520/yuki/runtime/PluginSettings.java) 是唯一配置入口，构造时完成「定位文件 → 探测语言 → 建源 → 首次加载」。

### 文件映射

| 服务器文件 | 资源默认值 | 内容 |
|------------|-----------|------|
| `plugins/Yuki/settings.yml` | `settings/<lang>.yml` | 主配置：输出、同步、功能、Hook、缓解 |
| `plugins/Yuki/messages.yml` | `messages/<lang>.yml` | 所有文本消息与告警模板 |
| `plugins/Yuki/check.yml` | `checks/<lang>.yml` | 每个检查的阈值/衰减/开关 |
| `plugins/Yuki/punishments.yml` | `punishments/<lang>.yml` | 惩罚组与命令 |
| `plugins/Yuki/database.yml` | `databases/<lang>.yml` | 数据库类型与连接参数 |

`settings.yml` 在仓库根资源中还有一份「构建元信息」版本（`Name/Version/EntryClass/EntryPoint/InfPort/KeepClasses`），它不参与运行时配置，真正的运行时默认值在 `settings/<lang>.yml`。

### 语言探测

```
settings.yml 存在 → 读取 language
  "en" → Language.EN
  其他/失败 → Language.ZH
```

`language` 只支持 `zh` / `en` 两种；修改后需要重载。

### DynamicConfig 源

```java
config = new DynamicConfig(language);
config.addSource(Yuki.class, "settings",     settingsFile);
config.addSource(Yuki.class, "databases",    databaseFile);
config.addSource(Yuki.class, "messages",     messagesFile);
config.addSource(Yuki.class, "punishments",  punishFile);
config.addSource(Yuki.class, "checks",       checkConfigFile);
```

所有读取都通过 `config.getXxxElse(key, default)`，在代码中直接给默认值，因此**缺失键不会导致 NPE**。

---

## 2. reload 流程

[PluginSettings.reload()](../../src/main/java/cn/aeth520/yuki/runtime/PluginSettings.java#L85-L170) 的顺序：

1. `config.saveAllDefaults(false)`：把 jar 内缺失的键补写到磁盘。
2. `config.loadAll()`：重新读入全部 YAML。
3. `ConfigMigration.updateConfig(file, "settings/<lang>.yml")` 等四次（`punishments` 受 `function.config-refresh.punishments` 控制）。
4. 校验并夹紧 `limit.transaction-timeout` 到 `[1, 180]`，越界时打印警告。
5. 编译 `output.client-brand.ignores` 正则列表 `ignoredClientPatterns`。
6. 读取布尔开关到字段（见下表）。

### 配置更新器 ConfigMigration

[ConfigMigration.updateConfig](../../src/main/java/cn/aeth520/yuki/util/yaml/ConfigMigration.java#L26-L102) 的行为：

- 若用户文件 `config-version` 等于插件版本则直接返回。
- 否则计算「jar 有、用户没有」的键集合，且父节点必须已存在才补写。
- 键路径任一层注释含 `!no-update` 则跳过。
- 补写值并同步注释，最后写入 `config-version`。

因此升级插件时，**新增配置项会自动补齐，用户的已有值不会被覆盖**。

---

## 3. 配置字段与开关

`PluginSettings` 在 reload 后缓存以下字段（供检查热路径直接读取，避免重复解析 YAML）：

| 字段 | 配置键 | 说明 |
|------|--------|------|
| `maxPingTransaction` | `limit.transaction-timeout` | 事务超时（秒），夹紧 1–180 |
| `experimentalChecks` | `function.experimental` | 是否启用全部实验性检查 |
| `experimentalCheckAllowlist` | `function.experimental-checks` | 逐项放行的实验性检查名；小写缓存，精确匹配 `name` / `configName`（`experimentalChecks` 为 true 时不生效） |
| `ignoreDuplicatePacketRotation` | `mitigates.duplicate.ignore` | 1.17+ 重复包是否忽略旋转 |
| `highPingKick` / `highPingThreshold` / `highPingDuration` | `function.transaction.kick-high-ping.*` | 高延迟踢出 |
| `hookMythicMobs` | `hooks.mythicmobs` | |
| `hookMyPet` / `hook7yPay` / `hookWorldGuard` | `hooks.mypet` / `hooks.7-pay` / `hooks.world-guard` | |
| `mitigate*` | `mitigates.*` | 缓解策略（攻击、无减速、无效破坏、位置、鞘翅、三叉戟、击退、视觉、自动图腾、背包） |

`isIgnoredClient(brand)` 用预编译正则匹配客户端品牌。

### settings.yml 主要分区（默认资源）

| 分区 | 关键键 |
|------|--------|
| `language` | `zh` / `en` |
| `output` | `alerts.console`、`verbose.console`、`client-brand.should-kick/ignores`、`spectators.*` |
| `sync` | `enable`、`movement.*`、`vehicles.*` |
| `function` | `transaction.*`、`lag-track.*`、`command-blocker.*`、`config-refresh.*`、`command-punish.*`、`placeholder.*`、`kick-broadcast`、`fix-duplicate-command-punish`、`ignore-elytra`、`knock-back.*`、`freeze.*`、`experimental`、`experimental-checks`、`develop.*`、`limit.*`、`performance.*` |
| `discord` | `enabled`、`webhook-url`、`username`、`avatar-url` |
| `hooks` | `mythicmobs`、`7-pay`、`world-guard` |
| `mitigates` | 各类缓解开关 |
| `features` | `checks.*`、`performance.monitor`、`discord.webhook`、`dump.diagnostic` |

> `function.command-punish.command` 支持 `%random_int%`、`%random_string%`、`%anticheat%`、`%anticheat_color%`、`%world%`、`%transaction_ping%`、`%keepalive_ping%`、`%player%`、`%server%`。
> `function.placeholder.*` 会注册为 `%yuki_placeholder_<key>%`，值可以是单条命令或命令列表（列表按顺序逐条执行）。

---

## 4. 检查配置（check.yml）

`checks/<lang>.yml` 以**检查类名**为一级键：

```yaml
NoSlowBlocking:
  threshold: 0.018
  setback-vl: 15
  decay: 0.15

MovementValidation:
  strictness: "balanced"   # strict / balanced / lenient / chaos
  special: false
  silent: false
  refresh-blocks: false
  ignore-ghost-block: false
  join-wait-time: 5
  decay: 0.85
```

检查实例在构造时通过 `@CheckData(configName = ...)` 定位这些键，再由 `Check.reload()` 读取。常用键：

- `threshold`：触发阈值
- `setback-vl`：触发 setback 的 VL
- `decay`：VL/缓冲衰减
- `max-vl`：最高 VL（到顶执行最终惩罚命令）
- `experimental`：是否归入实验性
- `enabled`：开关

---

## 5. 多语言与文本渲染

[Translations.java](../../src/main/java/cn/aeth520/yuki/runtime/Translations.java) 负责所有文案的格式化：

| 方法 | 行为 |
|------|------|
| `format(s)` | 替换 `%prefix%` → `anticheat-prefix`，再做颜色转换 |
| `i18n(key)` | 取 `messages.yml` 的值并加前缀；找不到时原样返回 key |
| `i18nWithoutPrefix(key)` | 同上但不加前缀 |
| `i18n(player, key)` | 追加 `%player%` 替换 |
| `i18n(data, key)` | 先经 `replaceVariables`，再替换 `%data%` |
| `toUnlabeledString(vec)` | 向量调试输出 |

### 常用消息键

| 键 | 用途 |
|----|------|
| `anticheat-prefix` | 统一前缀 |
| `only-player` / `no-permission` / `unknown-command` | 命令错误 |
| `not-found` / `not-online` / `not-data-user` | 玩家状态 |
| `output.alerts.format.normal` | 普通告警模板 |
| `output.alerts.format.proxy` | 代理告警模板 |
| `output.alerts.expsymbol` | 实验性标记 |
| `output.hover` | 悬停详情（多行） |
| `output.verbose.enable/disable` | 详细模式提示 |
| `broadcast` | 踢出/封禁公告 |
| `output.client-brand.format` | 品牌提示 |

### 告警占位符

[AlertCommands](../../src/main/java/cn/aeth520/yuki/runtime/AlertCommands.java) 在渲染时替换：

| 占位符 | 含义 |
|--------|------|
| `[alert]` / `[proxy]` | 告警正文 |
| `%check_name%` | 检查名 |
| `%vl%` / `%max_vl%` | 当前 / 最大 VL |
| `%add%` | 本次新增 VL（1 位小数） |
| `%verbose%` | 详细数据 |
| `%description%` | 检查描述 |
| `%exp%` | 实验性符号（非实验性为空） |
| `%special_random_string%` | AES 加密随机串（用于伪装命令） |

`output.hover` 额外支持 `%mix_ping%`、`%transaction_ping%`、`%keepalive_ping%`、`%tps%`、`%world%`、`%uuid%`、`%player%`。

---

## 6. 变量替换系统

[YukiApi](../../src/main/java/cn/aeth520/yuki/util/YukiApi.java) 实现 `AbstractAPI`，维护两张表：

- `staticReplacements`：`变量 → 字符串`
- `variableReplacements`：`变量 → Function<PlayerAPI, String>`

`replaceVariables(player, content, colors)` 会先替换静态变量，再替换动态变量（玩家为 `null` 时动态变量替换为空），最后做颜色与十六进制转换。

这使文案、惩罚命令、PlaceholderAPI 都能共用同一套占位符。

---

## 7. 功能开关（Feature Flags）

[FeatureFlags](../../src/main/java/cn/aeth520/yuki/runtime/FeatureFlags.java) 是全局单例：

| 默认 flag | 默认值 |
|-----------|--------|
| `checks.movement` / `combat` / `scaffold` / `player` / `misc` / `chat` / `multiactions` | `true` |
| `performance.monitor` | `true` |
| `discord.webhook` | `false` |
| `dump.diagnostic` | `true` |

- `loadFromConfig()` 从 `features.<key>` 读取。
- `setEnabled` / `reset` / `resetAll` 供 `/yuki features` 运行时切换。
- 只有注册过的 key 才允许修改。

---

## 8. 重载入口

管理员执行 `/yuki reload`（`Reload` 子命令）后，依次触发：

```
PluginSettings.reload()
  → Translations（无状态，直接生效）
  → Penalties.reload()（每玩家重建 PunishGroup）
  → FeatureFlags.reload()
  → StorageBootstrap（按需重连）
  → YukiApi 变量重注册
```

重载是异步执行的，避免阻塞主线程；配置读取全部走内存缓存字段。
