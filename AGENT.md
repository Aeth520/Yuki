# AGENT.md — Yuki 反作弊开发指南

面向 AI 编码代理的项目约定。修改代码前必读。

## 项目概述

- **Yuki** 是基于 packetevents 的 Minecraft 反作弊插件，预测引擎部分衍生自 GrimAC（GPL-3.0，合规声明见 README 许可证段）。
- 服务器与客户端都是 **1.8 – 最新版本全范围**（ViaVersion/ViaBackwards 桥接客户端）。任意组合都可能出现在生产环境，混合版本人群是常态，**任何"服务器/客户端恒为某版本"的假设都不成立**。
- `plugin.yml` 的 `api-version: 1.13` 是**跨版本正确写法，勿删**：1.8-1.12 服务器不认识该字段会直接忽略（实测可加载）；1.13+ 服务器据此走现代材质模式。只有声明值高于服务器版本（如 1.20 声明跑在 1.16 上）才会被拒绝。
- 版本号见 `build.gradle.kts` 的 `version`；当前 `26.12.10`。
- 有轻量单元测试（`src/test/java`，`./gradlew test`）：目前覆盖惩罚配置完整性、检查名匹配、注册表声明合法性、惩罚命令解析、Phase 碰撞判据、实验性检查放行门。**行为验证仍靠服务器实测**，单测只守住「配置与代码不脱节」这一层。

## 构建与部署

```powershell
# Windows / PowerShell（项目根目录）
.\gradlew.bat build -x test --console=plain -q
```

- 产物：`build/libs/Yuki-<version>.jar`（用带版本的，不用 `-plain.jar`）。
- MongoDB 驱动默认不打包，需要时加 `-PdbDrivers=mongodb`；缺失时自动降级 SQLite。
- 部署到服务器：替换 jar + 重启。**`plugins/Yuki/` 下的 checks.yml / punishments.yml / messages.yml 不会自动更新**，改了 resources 里的配置必须手动删除服务器上的旧文件让其重新生成，否则新配置不生效。

## 目录结构（关键部分）

```
src/main/java/cn/aeth520/yuki/
├── Yuki.java / PluginLoader.java       # 插件入口与装配门面
├── check/
│   ├── Check.java / CheckData.java     # 检查基类与注解
│   ├── combat/                         # aim、click、killaura、reach、velocity、autoblock
│   ├── movement/                       # noslow、sprint、vehicle、elytra、groundspoof
│   ├── player/                         # autoclicker、autototem、badpackets、scaffold、timer、blink
│   ├── misc/                           # chat、client、packet、spam、ghostblock、visual
│   ├── type/                           # PacketCheck/RotationCheck/PositionCheck/...
│   └── util/                           # RotationTracker（灵敏度/GCD）、ClickTracker
├── motion/                             # 移动预测引擎
│   ├── engine/                         # 物理/流体/载具复现（Normal、Water、Lava、Elytra、Rideable）
│   └── tick/                           # 按实体类型分派的 MovementTicker
├── runtime/                            # 管理器层
│   ├── ServiceRegistry.java            # 长期服务的类型化容器（setter 仅包内可见）
│   ├── RootService.java                # 组装根：按阶段表启动、逆序回滚
│   ├── StartupSequence.java            # 启动/钩子/关闭三步的有序列表
│   ├── CheckRegistry.java              # 检查声明表（增删检查只改这里）
│   ├── CheckPhase.java                 # 处理阶段枚举，每阶段绑定必需接口
│   ├── SessionRegistry.java            # UUID → PlayerSession
│   ├── Penalties.java                  # 惩罚执行（假反作弊名/假时长等心理战）
│   └── SetbackTeleports.java        # 回退传送
├── player/PlayerSession.java           # 每玩家上下文（检查、镜像、采样历史）
├── pipeline/packets|bukkit/            # 事件入口
├── protocol/                           # 版本常量、方块状态、包体编解码
├── state/                              # 帧/快照/采样等值类型
├── core/                               # 启动阶段、数据库、tick 注册
├── block/ + math/ + entity/ + util/    # 碰撞形状、数学、实体追踪、通用能力
└── api/ + config/ + command/ + gui/    # 对外契约、配置、命令、界面

src/main/resources/
├── checks/{zh,en}.yml                  # 检查开关与阈值（中英双语同步改）
├── punishments/{zh,en}.yml             # 惩罚命令（中英双语同步改）
└── messages/{zh,en}.yml                # 告警文案（中英双语同步改）
```

## 检查生命周期

**新增检查：**
1. 写类：继承合适的 type（`PacketCheck` / `RotationCheck` / `PositionCheck` / `PostPredictionCheck` / `BlockPlaceCheck` 等），加 `@CheckData(name, configName, type, decay, ...)`。
2. 注册：在 `CheckRegistry.DECLARATIONS` 加一行 `declare(类, 类::new, 阶段)`，阶段见 `CheckPhase`。
3. 配置：`checks/zh.yml` 和 `en.yml` 都要加配置段（双语同步）。
4. 惩罚（可选）：`punishments/zh.yml` 和 `en.yml` 加对应段。

**删除检查：** 删源文件 + 删 `CheckRegistry` 注册项 + 删两份 punishments 配置段。资源文件里的残留段不会崩溃但应清理。

**历史删除记录（不要复活）：** 旧编号制下的自动格挡、坏包、多动作三条（100% 误判）；旧自动图腾第四条（与前一条完全重复）；旧聊天签名检查（1.19.3+ 签名可选，离线服必然误判）；旧连点器卡方检查（卡方方向写反，只抓人类不抓连点器）。这些实现已整体移除，对应配置段不再生效。

**等效禁用（保留但别修活）：** ImpossibleMotion（设计即误判，`motionY != 0.4` 的笔误恰好使其无害）；MessageRepetition、VehicleSaddleState、PacketKeepAliveEcho、PacketEntityExistence、PacketInteractSpoof。

**版本门控的活跃检查（两边分支都是真实流量，勿删）：** 服务器版本门如 ScaffoldPlacement（仅 1.8-1.12 服务器运行）、ScaffoldDirection（1.8 服务器 faceId 255 特例）、ClickerDeviation / ClickerAverageInterval / ClickerPoorRandom（1.8 服务器采样分支）、AttackLatencyPattern（<1.17 事务确认）、CrashWindowClick / CrashSign（legacy 分支）；客户端版本门如 ScaffoldHitVector（<1.12 cursor 校验）、ClickerStdConsistency（<1.17）、ClickerNegativeInterval（1.8 客户端）、ExploitPaperDupe / ExploitBookEdit 书名长度、BlinkSync 虚空高度（1.18+ 世界 -70）。

## 硬性代码约定（违反必出误判/崩溃）

1. **攻击判定**：只能用 `INTERACT_ENTITY` 包且过滤 `InteractAction.ATTACK` 动作。`ANIMATION`（挥臂）只可用于点击频率统计，绝不可作为攻击依据（扔雪球/吃东西会误判）。
2. **事件异步**：所有事件构造用 `super(true)`（Netty I/O 线程上下文）。同步事件与 PlayerSession 初始化线程冲突。
3. **时间差**：必须用与上次采样的真实差值，禁止用绝对墙钟时间做帧间差。
4. **发包顺序**：顺序类检查必须符合 vanilla tick 顺序（动作包先于 ENTITY_ACTION），否则站着吃东西、边跑边吃会误判。
5. **材质名配置必须新旧双写**：Bukkit `Material` 枚举随服务器版本变化（1.8-1.12 认 `FENCE`/`GATE`，1.13+ 认 `OAK_FENCE` 等扁平化名）。配置里的材质列表要同时包含两套名字，各版本服务器只解析自己认识的条目（不认识的只在 debug 通道记一次后跳过，无副作用）。ray-trace-blacklist 是范例。代码内部统一用 packetevents 的 `StateTypes`（跨版本抽象），不要直接依赖 Bukkit Material 做版本敏感判断。
6. **调度 API**：`BukkitRunnable.runTaskTimerAsynchronously(Plugin, long, long)` 形式，跨版本安全。
7. **区块更新**：`CompensatedWorld` 必须传 `blockVersion`（`serverVersion.toClientVersion()`），不可传 null。
8. **配置解析**：结果缓存到字段（`reload()` 里读），不要在热路径（每攻击/每 tick）重读；无效配置名只警告一次。
9. **`Location.add()` 会原地修改自身**：连续探测多方块时必须 `clone().add(...)`。
10. **实体与类型比较**：`getTarget().getType() == EntityTypes.PLAYER`，直接拿实体和类型常量比恒为 true（RotationPathDeviation 教训）。
11. **yaw 差值**：必须处理 360° 环绕（179→-179 是 2° 不是 358°），统一用 `RotationTracker.getDeltaYaw()`，不要本地 `to-from` 重算。
12. **isExempt 取反**：采样条件是 `!isExempt(...)`。写成 `isExempt(...)` 会导致只对豁免玩家采样（ClickerNegativeInterval、ClickerAverageSpread、ClickerOscillation 教训）。
13. **分支结构**：`else if (isFlying(...))` 不能嵌在 `ANIMATION`/`INTERACT_ENTITY` 分支内部——包类型互斥，恒为死代码（ClickerDeviation、ClickerAverageInterval、ClickerNoRandom、ClickerBadRandom 教训）。
14. **版本门没有死代码，改逻辑必须两边都顾**：
    - 服务器版本门（`getServerVersion()`）和客户端版本门（`player.getClientVersion()`）都是 1.8–最新全范围，每个分支都可能有真实流量。
    - 版本 return 必须放在**采样之前**，否则另一版本的客户端样本队列只进不出（ClickerStdConsistency 教训）。
    - 1.8 客户端经 ViaVersion 连入时，包时序会被翻译层改变（攻击/挥手顺序等），发包顺序类检查对老客户端误判时优先怀疑 Via 翻译。
15. **惩罚命令**：默认 `kick` 不用 `ban`；kick 后不跟时长（Bukkit 不解析，纯装饰已全部移除）。`mute`/`ban` 的时长是真实的。
16. **utilityClass**：`@CheckData(utilityClass = true)` 的类不注册权限、不计入检查列表。

## 惩罚系统语义

命令格式 `"VL阈值:延迟秒 命令"`，如 `"8:0 yuki delay %random_int% kick %player% ..."`。
- `[save]` `[alert]` `[ban]` `[banip]` `[warn]` 是内置动作标记；其余走 console 命令派发。
- `%anticheat%`/`%anticheat_color%` 随机假反作弊名、`%special_random_string%` 是 AES 加密的检查 ID、`yuki delay` 假装人工处理——**这套心理战是设计意图，不是 bug，不要"修复"**。
- `function.fix-duplicate-command-punish` 防止同 tick 重复惩罚。

## 已知架构弱点（改动前了解）

- **灵敏度反推管线**（`calculateSensitivity()` / `totalSensitivity`）是大量 Aim/Analysis 检查的前置门，需要观察到重复 GCD 桶才收敛；纯合成 aimbot（无鼠标输入）永远不收敛，相关检查对其静默失效。
- **RotationModelInference ML**：z-score 滚动归一化只能抓"开启瞬间"，作弊持续约 3 秒后窗口被污染即失效；需要绝对阈值特征才能抓稳态。
- **VelocityIgnore strict 档**（0.0001）需要完整不确定性模型，误判风险自负；balanced（0.01）是默认推荐。
- velocity 偏移计算必须**先开方再扣减**不确定性（`reduceOffset(Math.sqrt(resultAccuracy))`），顺序反了会把线性 0.1-0.17 以下的偏移全部清零。

## 调试技巧

- 告警 verbose 由 `AlertCommands` 统一渲染（每行 trim、`»` 前缀、空数据显示 `N/A`）。
- `RotationDerivativeFlow` 有 `DEBUG_PLAYERS` 机制可向开启 verbose 的管理员推送逐 tick 数据。
- 误判排查先看：检查是否刚被修活（历史 bug 见上文约定 11-13）、配置文件是否旧版未重新生成、目标/攻击/灵敏度三管线是否收敛。
- 服务器日志刷 `Invalid material` → 配置里存在旧版材质名（见约定 5）。

## 语言与文档

- 代码注释、提交信息、回复用户：跟随用户当前语言（本项目用户用中文）。
- README 类文档需提供中文和英文双版本。
- verbose/告警格式要求美观：前缀统一、对齐、空值 fallback，不要裸数据堆砌。
