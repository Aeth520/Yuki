# 11 · 命令系统

Yuki 只有一个对外命令 `/yuki`（别名 `yk`、`gr`），内部按子命令分发，全部实现集中在 `command/` 包。

---

## 1. 注册链路

```
CommandInit.init()
  └─ CommandBuilder.registerCommand(plugin, new MainCommand(), "主命令", "yuki", "gr")
       ├─ plugin.getCommand("yuki") 存在则复用（plugin.yml 已声明）
       ├─ 否则反射构造 PluginCommand 并注册到 CommandMap
       ├─ setPermission("yuki.commands")
       └─ setExecutor / setTabCompleter(MainCommand)
```

相关代码：

- [CommandInit.java](../../src/main/java/cn/aetheris/yuki/core/plugin/init/CommandInit.java)
- [CommandBuilder.java](../../src/main/java/cn/aetheris/yuki/util/command/CommandBuilder.java)
- [plugin.yml](../../src/main/resources/plugin.yml) 中 `commands.yuki` 声明了 `aliases: [yk]`

> 代码额外把 `gr` 注册为别名，这是与 `function.command-punish.command` 默认值（`yuki delay ...`）配合的兼容别名。

---

## 2. 骨架

### MainCommand

[MainCommand.java](../../src/main/java/cn/aetheris/yuki/command/MainCommand.java#L13-L98)：

- `Map<String, AbstractCommand> subCommands`，构造时 `register()`。
- 无参数 → 输出 `commands.help.message`。
- 未知子命令 → `unknown-command`。
- 参数切分：`Arrays.copyOfRange(args, 1, args.length)` 交给子命令。
- Tab 补全：第一层列出有权限的子命令名，后续委托给子命令的 `onTabComplete`。

### AbstractCommand

[AbstractCommand.java](../../src/main/java/cn/aetheris/yuki/command/AbstractCommand.java) 统一处理：

| 检查 | 行为 |
|------|------|
| `onlyPlayer && !(sender instanceof Player)` | 输出 `only-player` |
| `permission != null && !hasPermission` | 输出 `no-permission` |
| 通过 | 调用 `execute(Player, …)` 或 `execute(CommandSender, …)` |

子类只需实现 `execute` 与可选的 `tabCompleter`；`Command` 接口定义了三种方法便于平台抽象。

---

## 3. 子命令一览

| 子命令（别名） | 类 | 权限 | 仅玩家 | 说明 |
|---------------|----|------|--------|------|
| `help` | `Help` | `yuki.commands.help` | ✗ | 帮助列表 |
| `info` / `version` | `Info` | `yuki.commands.info` | ✗ | 插件与运行信息 |
| `reload` | `Reload` | `yuki.commands.reload` | ✗ | 重载配置 |
| `alerts` | `Alerts` | `yuki.commands.alerts` | ✓ | 切换告警订阅 |
| `verbose` | `Verbose` | `yuki.commands.verbose` | ✓ | 切换详细模式 |
| `debug` | `Debug` | `yuki.commands.debug` | ✗ | 切换调试输出 |
| `consoledebug` | `ConsoleDebug` | `yuki.commands.console-debug` | ✗ | 控制台调试开关 |
| `profile` | `Profile` | `yuki.commands.profile` | ✗ | 玩家档案（变量渲染） |
| `log` / `logs` | `Log` | `yuki.commands.log` | ✗ | 按 flag ID 上传日志 |
| `history` / `hist` | `History` | `yuki.commands.history` | ✗ | 查询违规历史（`clear` 需 `yuki.commands.history.clear`） |
| `spectate` / `spec` | `Spectate` | `yuki.commands.spectate` | ✓ | 旁观玩家 |
| `stopspectating` / `stopspec` | `StopSpectate` | `yuki.commands.stopspectating` | ✓ | 退出旁观（`here` 需 `.here` 权限） |
| `freeze` | `Freeze` | `yuki.commands.freeze` | ✗ | 冻结玩家 |
| `unfreeze` | `UnFreeze` | `yuki.commands.unfreeze` | ✗ | 解冻 |
| `setback` | `Setback` | `yuki.commands.setback` | ✗ | 强制回弹，模式 `sync/normal/nonsimulating`，需 `yuki.commands.setback.<mode>` |
| `mitigate` | `Mitigate` | `yuki.commands.mitigate` | ✗ | 手动缓解，类型见下表，需 `yuki.commands.mitigate.<type>` |
| `punish` | `Punish` | `yuki.commands.punish` | ✗ | 手动执行惩罚 |
| `control` | `Control` | `yuki.commands.control` | ✗ | 玩家控制（视角/位置干预） |
| `controlcheck` | `ControlCheck` | `yuki.commands.controlcheck` | ✗ | 切换指定检查的启用状态 |
| `delay` | `Delay` | `yuki.commands.delay` | ✗ | 延迟执行命令（`yuki delay <秒> <命令>`） |
| `perf` / `benchmark` | `Perf` | `yuki.commands.perf` | ✗ | 性能统计（最慢检查/TPS/MSPT） |
| `features` | `Features` | `yuki.commands.features` | ✗ | 功能开关管理 |
| `dump` | `Dump` | `yuki.commands.dump` | ✗ | 导出诊断 JSON |
| `sendalert` | `SendAlert` | `yuki.commands.send-alert` | ✗ | 手动发送告警 |
| `discordtest` | `DiscordTest` | `yuki.commands.discordtest` | ✗ | 测试 Discord Webhook |
| `crash` | `Crash` | `yuki.commands.crash` | ✗ | 使目标客户端崩溃（测试用） |
| `decrypt` | `Decrypt` | `yuki.commands.decrypt` | ✗ | 解密 `%special_random_string%` |
| `develop` | `Develop` | `yuki.commands.develop` | ✗ | 切换开发模式（写 `function.develop.enable`） |

### `mitigate` 类型

| 类型 | 行为 |
|------|------|
| `damage` | `data.mitigateDamage()` 降低伤害 |
| `resetitem` | `NMSUtils.resetItemUsage(target)` |
| `knockback` / `kb` | 按 `knock-back.x/y/z` 设置速度 |
| `rotate` | `data.randomiseAim(target, loc)` 打乱瞄准 |
| `shuffle` | 随机切换快捷栏并刷新背包 |
| `food` | 清空饥饿值，1 秒后恢复 |
| `resync` | `data.resyncPose()` |
| `killaura` | 把目标临时传送到攻击者身后，若目标仍攻击则 `KillAuraG.flagAndAlert` |

默认类型由 `commands.mitigate.default-type`（缺省 `damage`）决定；`knock-back.*` 与 `commands.mitigate.types.killaura.tick` 可配置。

### `setback` 模式

| 模式 | 说明 | 权限 |
|------|------|------|
| `sync` | 同步回弹 | `yuki.commands.setback.sync` |
| `normal` | 常规回弹 | `yuki.commands.setback.normal` |
| `nonsimulating` | 非模拟回弹 | `yuki.commands.setback.nonsimulating` |

默认模式由 `commands.setback.default-type` 决定。目标持有 `yuki.nosetback` 时拒绝执行。

---

## 4. 权限模型

### 命令权限

- 主命令：`yuki.commands`（`CommandBuilder` 注册）。
- 子命令：各自 `yuki.commands.<name>`。
- 敏感子能力：`yuki.commands.setback.<mode>`、`yuki.commands.mitigate.<type>`、`yuki.commands.history.clear`、`yuki.commands.stopspectating.here`。
- Tab 补全对无权限的子命令直接隐藏。

### 检查豁免权限

[CheckManager.init()](../../src/main/java/cn/aetheris/yuki/functionality/CheckManager.java#L268-L293) 异步注册：

```
yuki.exempt.<configName 小写>
```

- 跳过 `isUtilityClass() == true` 的检查（基础设施类，不视为检测）。
- 已存在则强制设为 `PermissionDefault.FALSE`（默认不给任何人）。

### 玩家级豁免

| 权限 | 作用 |
|------|------|
| `yuki.exempt` | 豁免所有检查 |
| `yuki.exempt.setback` | 豁免回弹（`[setback]` 与 `/yuki setback`） |
| `yuki.exempt.cancel` | 豁免事件取消 |
| `yuki.exempt.highpingkick` | 豁免高延迟踢出 |
| `yuki.nosetback` | 不允许被强制回弹 |
| `yuki.staff` | 员工权限集合（含命令与告警） |
| `yuki.antiplugin` | 插件列表伪装 |
| `yuki.brand` | 查看客户端品牌 |

---

## 5. 命令与惩罚配置的联动

`/yuki delay <秒> <命令>` 被大量用于惩罚模板：

```yaml
- "90:0 yuki delay %random_int% kick %player% %anticheat% ..."
```

`Delay` 把剩余参数拼接为命令，延迟后由控制台执行，用于制造「非即时踢出」的观感。

`/yuki punish <player> <check>` 则直接复用 `PunishmentManager` 的惩罚执行链，便于人工验证配置。

---

## 6. 新增子命令的步骤

1. 在 `command/sub/` 新建类，继承 `AbstractCommand`，构造器传 `(描述, 权限, onlyPlayer)`。
2. 实现 `execute(...)`；需要补全则覆写 `tabCompleter(...)`。
3. 在 [MainCommand.register()](../../src/main/java/cn/aetheris/yuki/command/MainCommand.java#L25-L60) 中 `registerSubCommand("名字", new Xxx())`，需要别名就多注册几行。
4. 在 `messages/<lang>.yml` 增加 `commands.<name>.*` 文案（`i18n` 找不到时会原样返回 key，不会崩）。
5. 若需要新权限节点，在 `plugin.yml` 的 `permissions` 下补充说明（授权仍由服主决定）。
