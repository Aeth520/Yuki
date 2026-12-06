# 07 · 协议与事件入口

Yuki 的所有检测都从「外部事件」开始。外部事件有两条完全不同的注册链路：

| 链路 | 框架 | 线程 | 注册入口 | 用途 |
|------|------|------|----------|------|
| 数据包 | PacketEvents | Netty I/O 线程 | [PacketListenerInit.java](../../src/main/java/cn/aetheris/yuki/core/plugin/init/PacketListenerInit.java) | 采样、预测、发包拦截、世界镜像 |
| Bukkit 事件 | Bukkit PluginManager | 主线程 | [ListenerInit.java](../../src/main/java/cn/aetheris/yuki/core/plugin/init/ListenerInit.java) | 方块放置/破坏、聊天、命令、动画等真实业务事件 |

理解这一层的关键是「**谁先看到包、谁决定取消、谁回写玩家状态**」。

---

## 1. 数据包监听器注册

[PacketListenerInit.init()](../../src/main/java/cn/aetheris/yuki/core/plugin/init/PacketListenerInit.java#L21-L64) 在 `RootService` 的装配阶段执行，固定注册 19 个监听器，再按服务端版本追加：

```
PreViaCheckManagerListener      ← 传送/旋转/击退队列（Via 之前）
PacketConfigurationListener
PacketPlayerJoinQuit
PacketPingListener
PacketPlayerDigging
PacketPlayerAttack
PacketEntityAction
PacketBlockAction
PacketSelfMetadataListener
PacketServerTeleport
PacketPlayerCooldown
PacketPlayerRespawn
CheckManagerListener            ← 检查分发主干
PacketPlayerSteer
PacketPlayerWindow
PacketPlayerFlying
PacketPlayerVehicleMovement
PacketPlayerTabComplete
PacketServerDeclareCommands
PacketHidePlayerInfo
```

版本门控：

| 条件 | 追加监听器 |
|------|-----------|
| `>= 1.13` | `PacketServerTags` |
| `>= 1.9` | `PacketPlayerUseTotemListener` |
| `>= 1.18` | `PacketWorldReaderEighteen` |
| `<= 1.8.8` | `PacketWorldReaderEight` |
| 其他 | `BasePacketWorldReader` |

### 优先级总览

PacketEvents 的 `PacketListenerPriority` 决定同一事件内的执行顺序（同一优先级按注册顺序）。

| 监听器 | 优先级 | 职责 |
|--------|--------|------|
| `CheckManagerListener` | `LOWEST` | 主干分发：调用 `CheckManager` 的所有管线 |
| `PreViaCheckManagerListener` | `LOWEST` | Via 转换前的状态修正，先于检查处理 |
| `PacketPlayerFlying` | `LOWEST` | flying 包计时器与位置/朝向提交 |
| `PacketPlayerDigging` / `PacketPlayerAttack` | `LOWEST` | 破坏/攻击动作采样 |
| `PacketPlayerSteer` / `PacketPlayerVehicleMovement` | `LOWEST` | 载具输入与移动 |
| `PacketPlayerTabComplete` | `LOWEST` | Tab 补全响应过滤 |
| `PacketServerDeclareCommands` | `LOWEST` | 从 `DECLARE_COMMANDS` 命令树摘除本插件命令节点（`function.command-blocker.hide-declare-commands`，默认开；`yuki.antiplugin`/`yuki.commands` 权限豁免；1.13 以下无此包） |
| `PacketPingListener` | `LOWEST` | Ping / 延迟采样 |
| `PacketEntityAction` | `LOWEST` | 潜行、疾跑、开背包等实体动作 |
| `PacketConfigurationListener` | `LOWEST` | 客户端配置阶段 |
| `PacketServerTeleport` | `LOW` | 服务端传送跟随 |
| `PacketPlayerUseTotemListener` | `LOW` | 不死图腾使用 |
| `PacketPlayerWindow` | `NORMAL` | 窗口/容器事务 |
| `PacketSelfMetadataListener` | `HIGH` | 自身元数据同步 |
| `PacketBlockAction` | `HIGH` | 方块动作（音符盒、箱子等） |
| `PacketPlayerCooldown` | `HIGH` | 物品冷却 |
| `PacketPlayerRespawn` | `HIGH` | 重生状态重置 |
| `BasePacketWorldReader` | `HIGH` | 区块/方块镜像写入 |
| `PacketHidePlayerInfo` | `HIGHEST` | 旁观者信息隐藏，最后处理 |

---

## 2. 主干：CheckManagerListener

[CheckManagerListener.java](../../src/main/java/cn/aetheris/yuki/listener/packets/CheckManagerListener.java) 是所有检查的统一入口。

### 接收路径

```
onPacketReceive(event)
  ├─ 插件未完成启动 → return
  ├─ PlayerDataManager.getPlayer(user) == null → return
  ├─ checkManager.onPacketReceive(event)        // 分发给各管线
  ├─ PLAYER_BLOCK_PLACEMENT 特殊处理 → onBlockPlace(...)
  ├─ 包被取消 → cancelDuplicatePacket 标记
  └─ 排队区放置/破坏 → handleQueuedPlaces / handleQueuedBreaks
```

要点：

- `Yuki.isEnablePlugin()` 是硬门控，`Main` 在启动后延迟 20 tick 才置为 `true`，避免早期包进入未装配完成的 PlayerData。
- `PlayerData` 由 `PacketPlayerJoinQuit` 在登录时创建，退出时销毁；此处只做查表。
- 放置/破坏事件可能来自两个来源（Bukkit 事件与数据包），代码用队列 + 去重避免重复计入。

### 发送路径

`onPacketSend` 只处理 `PLAYING` 状态，然后交给 `checkManager.onPacketSend(event)`，供检查在服务端下行包上做补偿（例如同步修正、隐藏实体、取消包）。

### 分发目标

[CheckManager](../../src/main/java/cn/aetheris/yuki/functionality/CheckManager.java) 提供以下转发方法，每一种对应一条 `CheckPipeline`：

| 方法 | 管线 |
|------|------|
| `onPreViaPacketReceive` | `PRE_VIA_PACKET` |
| `onPrePredictionReceivePacket` | `PRE_PREDICTION` |
| `onPacketReceive` | `PACKET` |
| `onPacketSend` | 发送侧检查 |
| `onPositionUpdate` | `POSITION` |
| `onRotationUpdate` | `ROTATION` |
| `onVehiclePositionUpdate` | `VEHICLE` |
| `onPredictionFinish` | `POST_PREDICTION` |
| `onBlockPlace` / `onPostFlyingBlockPlace` | `BLOCK_PLACE` |
| `onBlockBreak` / `onPostFlyingBlockBreak` | `BLOCK_BREAK` |

---

## 3. 前置修正：PreViaCheckManagerListener

[PreViaCheckManagerListener.java](../../src/main/java/cn/aetheris/yuki/listener/packets/PreViaCheckManagerListener.java) 在 ViaVersion 改写协议之前运行，负责把「客户端原始包」转换成预测引擎可用的状态。

主要工作：

1. **载具传送队列**：`VEHICLE_MOVE` 时调用 `setbackTeleportUtil.checkVehicleTeleportQueue(...)`，把 `lastPacketWasTeleport` 写回 `packetStateData`。
2. **玩家传送队列**：flying 包同时含位置与朝向变化时，调用 `checkTeleportQueue(x, y, z)`；只含朝向时走 `pendingRotations` 匹配（按 transaction 对比 yaw/pitch）。
3. **重复包识别**：`isMojangStupid(...)` 判定 1.17+ 的重复 flying 包，写入 `lastPacketWasOnePointSeventeenDuplicate`。
4. **击退/爆炸预测**：调用 `KnockbackHandler.calculateFirstBreadKnockBack` / `calculateRequiredKB`、`ExplosionHandler.getFirstBreadAddedExplosion` / `getPossibleExplosions`，写入 `firstBreadKB`、`likelyKB`、`firstBreadExplosion`、`likelyExplosions`。
5. **状态提交**：`handleFlying(...)` 提交位置/朝向；载具分支更新 `lastX/Y/Z`、`x/y/z`、`yaw/pitch` 并触发 `onVehiclePositionUpdate`。
6. **挖掘处理**：`handleDigging(...)` 处理 `PLAYER_DIGGING`（开始/完成/取消）。
7. **Tick 边界**：`CLIENT_TICK_END` 重置 `serverOpenedInventoryThisTick` 与移动标志位。
8. **取消兜底**：包被取消时清空 `lastPacketWasTeleport` / `lastPacketWasOnePointSeventeenDuplicate`，避免状态污染。

---

## 4. PacketPlayerFlying：心跳与计时

[PacketPlayerFlying.java](../../src/main/java/cn/aetheris/yuki/listener/packets/PacketPlayerFlying.java) 负责维护所有「距上次 X 多少 tick」的计数器，例如：

- `lastFlyingDelay`
- 各类 `since...Ticks` 计时器（用于 Timer、AutoClicker、BadPackets 等检查的间隔判断）
- 位置与朝向的提交入口

它是纯状态维护层，不做判定；判定在 `CheckManager` 管线和预测引擎中完成。

---

## 5. 世界镜像读取器

三个世界读取器负责把服务端区块/方块数据写入 `CompensatedWorld`：

| 类 | 适用版本 | 说明 |
|----|----------|------|
| [PacketWorldReaderEighteen.java](../../src/main/java/cn/aetheris/yuki/listener/packets/worldreader/PacketWorldReaderEighteen.java) | `>= 1.18` | 新版区块格式（含 biomes 段） |
| [BasePacketWorldReader.java](../../src/main/java/cn/aetheris/yuki/listener/packets/worldreader/BasePacketWorldReader.java) | `1.9 – 1.17` | 通用调色板区块 |
| [PacketWorldReaderEight.java](../../src/main/java/cn/aetheris/yuki/listener/packets/worldreader/PacketWorldReaderEight.java) | `<= 1.8.8` | 1.8 区块格式 |

它们统一继承 `PacketListenerAbstract`，优先级 `HIGH`，处理 `CHUNK_DATA`、`BLOCK_CHANGE`、`MULTI_BLOCK_CHANGE` 等下行包，写入 `Column`（见 [06-world-block-collision.md](06-world-block-collision.md)）。

`listener/packets/patch/ResyncWorldUtil.java` 用于在检测到镜像错位时强制重同步区块。

---

## 6. Bukkit 监听器

[ListenerInit.init()](../../src/main/java/cn/aetheris/yuki/core/plugin/init/ListenerInit.java#L21-L60) 注册固定 12 个监听器：

| 监听器 | 职责 |
|--------|------|
| `PlayerAsyncChatListener` | 异步聊天（Paper 的 AsyncChatEvent） |
| `PlayerAnimationListener` | 手臂动画（攻击/使用物品） |
| `PlayerCommandListener` | 命令执行（反作弊命令探测、拦截） |
| `PlayerBlockPlaceListener` | 方块放置（与数据包放置合并） |
| `PlayerMovementListener` | 传送、载具等移动事件 |
| `PlayerAttackListener` | 实体攻击 |
| `PlayerJoinQuitListener` | 玩家登录/退出生命周期 |
| `ServerPistonListener` | 活塞推动方块，更新镜像 |
| `PlayerChatListener` | 同步聊天（旧版本） |
| `PlayerConsumeListener` | 消耗物品（吃/喝） |
| `PluginDisableListener` | 其他插件卸载时清理 hook |
| `ServerFreezeListener` | 服务器冻结（Paper） |

版本门控：

| 条件 | 追加 |
|------|------|
| `>= 1.9` | `PlayerInventoryListener`、`PlayerElytraListener` |
| `>= 1.13` | `PlayerUseTridentListener` |
| MythicMobs Hook 启用 | `MythicMobListener` |
| `hooks.world-guard: true` | `WorldGuardListener`（会打印绕过警告） |

Bukkit 监听器位于 `listener/bukkit/`，抽象基类为 `listener/bukkit/abstracts/AbstractListener`；数据包侧的抽象基类为 `listener/packets/abstracts/AbstractPacketListener`。

---

## 7. 第三方 Hook

Hook 位于 [core/plugin/hooks](../../src/main/java/cn/aetheris/yuki/core/plugin/hooks)：

| Hook | 作用 |
|------|------|
| `PacketEventsHook` | 初始化/关闭 PacketEvents，提供 `ServerVersion` |
| `ViaPluginHook` / `ViaPipelineEnforcer` | ViaVersion 管道顺序与兼容 |
| `FloodgateHook` | 基岩版账号识别 |
| `GeyserManager`（`functionality`） | Geyser 玩家 UUID/品牌/API 桥接 |
| `PlaceholderAPIHook` | `%server%` 等变量 |
| `MythicMobsHook` | 自定义怪物实体尺寸/属性 |
| `TABHook` | TAB 插件兼容 |
| `PaperMCHook` | Paper 映射命名空间 |
| `PayPluginHook` | 7-pay 经济插件 |
| `RegistryHook` | 注册表相关工具 |

插件消息通道：`listener/channel/GeyserChannelListener.java` 处理 `Geyser` 的 plugin message。

`Yuki.onEnable()` 另外注册：

- `PluginLoadListener`：延迟处理后加载的插件依赖。
- `ViaVersionCompatListener`：Via 加载完成后重新校准管道。

---

## 8. 线程模型与约束

```
Netty I/O 线程
  ├─ PreViaCheckManagerListener
  ├─ CheckManagerListener → CheckManager → 各检查 / MovementCheckRunner
  └─ 世界读取器 → CompensatedWorld

主线程（Bukkit）
  ├─ Bukkit 监听器（放置、破坏、聊天、命令、活塞…）
  ├─ 命令执行（/yuki …）
  └─ 惩罚命令 dispatch / 踢出 / 封禁

异步线程
  ├─ 配置重载（`/yuki reload`）
  ├─ 权限注册
  ├─ Tick / 性能统计
  └─ Discord Webhook 推送
```

由此产生的硬约束（与 [AGENT.md](../../AGENT.md) 一致）：

- 检查逻辑运行在 Netty 线程，**禁止直接调用 Bukkit API**（除少数线程安全方法）。
- 需要主线程操作时使用调度器（`Bukkit.getScheduler().runTask(...)`）。
- 事件默认异步（`YukiCancellableEvent.super(true)`），事件处理器不得假设主线程。
- 发包顺序与 transaction 对应关系是预测正确性的前提，前置监听器必须在 `LOWEST` 优先级完成状态修正。
