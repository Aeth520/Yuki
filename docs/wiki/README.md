# Yuki 反作弊 · Code Wiki

Yuki 是一款基于 **PacketEvents** 的 Minecraft 反作弊插件，采用「数据包驱动的世界镜像 + 客户端移动预测引擎 + 注解式检查注册」架构，覆盖移动、战斗、玩家行为、搭建/破坏、杂项等 260+ 个检查实现类。

> 本 Wiki 基于仓库当前源码（`version = 26.12.10`）静态分析生成，只描述代码中真实存在的结构。

---

## 项目速览

| 维度 | 事实 |
|------|------|
| 插件主类 | `cn.aeth520.yuki.Yuki`（`plugin.yml` 中 `main`） |
| 插件名 / 版本 | `Yuki` / `26.12.10`（`build.gradle.kts` 的 `version`） |
| `api-version` | `1.13`（跨版本兼容写法，勿改） |
| 加载阶段 | `load: POSTWORLD` |
| 构建工具 | Gradle（Kotlin DSL）+ Shadow + Lombok + Manifold |
| 编译目标 | Java 17（`sourceCompatibility/targetCompatibility`） |
| 运行要求 | Java 17+（`BukkitPlatform.checkJavaVersion()` 硬性校验） |
| 数据包框架 | PacketEvents 2.15.1（内置并 shadow 打包，支持 1.8.8 ~ 26.4） |
| 源码规模 | `src/main/java` 下 **738** 个 `.java` 文件 |
| 检查实现规模 | `check/` 下 **300** 个类（combat 99 / player 128 / movement 31 / misc 11 / util 20 / type 8 / 根 3），其中 `@CheckData` 类 **257** 个、实际检测类 **248** 个 |
| 版本支持 | README 与代码门控均为 1.8–最新（ViaVersion/ViaBackwards 混合流量）；已实测启动 1.8.8 / 1.9.4 / 1.12.2 / 1.17.1 / 1.20.4 / 1.20.6 / 1.21.7 / 1.21.11 / 26.3 / 26.4.1 |
| 单元测试 | 6 个（惩罚配置完整性 / 检查名匹配 / 注册表声明 / 命令解析 / Phase 碰撞判据 / 实验性检查放行门），CI 先跑测试再出 jar |

---

## 文档地图

| 文档 | 内容 |
|------|------|
| [01-overview-architecture.md](01-overview-architecture.md) | 整体架构、分层、线程模型、模块依赖图 |
| [02-lifecycle-bootstrap.md](02-lifecycle-bootstrap.md) | 启动/关闭生命周期：`Yuki` → `Main` → `PluginLoader` → `RootService` → `StartupSequence` |
| [03-player-data.md](03-player-data.md) | 玩家上下文 `PlayerSession`、`SessionRegistry`、世界/实体/背包镜像 |
| [04-check-system.md](04-check-system.md) | 检查基类、`@CheckData`、检查类型、`CheckRegistry`/`CheckIndex`、VL 与标记流程 |
| [05-prediction-engine.md](05-prediction-engine.md) | 移动预测引擎、移动类型分派、不确定性、3 tick 估算、Setback |
| [06-world-block-collision.md](06-world-block-collision.md) | 方块世界、区块、碰撞箱、放置/破坏快照、NMS 协议工具 |
| [07-protocol-listeners.md](07-protocol-listeners.md) | 数据包/Bukkit 事件入口、注册顺序、Via 适配 |
| [08-config-i18n.md](08-config-i18n.md) | 配置系统、中英双语资源、配置刷新与缓存 |
| [09-punishment-alerts.md](09-punishment-alerts.md) | 惩罚组、告警渲染、缓解策略、封禁/踢出、功能开关 |
| [10-storage.md](10-storage.md) | 存储抽象、BackendRegistry、OrmLite/MongoDB、违规记录 |
| [11-commands.md](11-commands.md) | `/yuki` 主命令、子命令实现、权限模型 |
| [12-api-events.md](12-api-events.md) | 对外 API、事件体系、Reaction 三态、第三方扩展点 |
| [13-utils-math.md](13-utils-math.md) | 工具库、数学/SIMD 向量、消息/日志/颜色 |
| [14-build-run-deploy.md](14-build-run-deploy.md) | 构建、数据库驱动裁剪、部署与排障 |
| [15-dependencies.md](15-dependencies.md) | 构建依赖、运行时 softdepend、Shadow 重定位表 |
| [16-checks.md](16-checks.md) | 248 项检查的完整清单、分组与默认启用条件 |

---

## 快速开始

```powershell
# 在仓库根目录构建（Windows / PowerShell）
.\gradlew.bat build -x test --console=plain -q

# 产物
# build/libs/Yuki-26.12.10.jar        （可部署的 shadowJar）
# build/libs/Yuki-26.12.10-plain.jar  （未重定位的普通 jar）
```

打包额外数据库驱动：

```powershell
.\gradlew.bat build -PdbDrivers=mysql,mongodb
```

默认仅打包 SQLite 驱动，缺失驱动时自动降级到 SQLite。

---

## 核心概念速查

| 概念 | 位置 | 说明 |
|------|------|------|
| `PluginLoader.INSTANCE` | [PluginLoader.java](../../src/main/java/cn/aeth520/yuki/PluginLoader.java) | 全局服务定位器，持有所有 Manager 单例 |
| `RootService` | [RootService.java](../../src/main/java/cn/aeth520/yuki/runtime/RootService.java) | 组合根，按阶段装配与逆序销毁 |
| `PlayerSession` | [PlayerSession.java](../../src/main/java/cn/aeth520/yuki/player/PlayerSession.java) | 单个玩家的全部状态、检查实例与镜像世界 |
| `Check` | [Check.java](../../src/main/java/cn/aeth520/yuki/check/Check.java) | 所有检查的基类，负责 VL、豁免、告警、Setback |
| `CheckRegistry` | [CheckRegistry.java](../../src/main/java/cn/aeth520/yuki/runtime/CheckRegistry.java) | 检查类到处理阶段的单一声明表 |
| `CheckIndex` | [CheckIndex.java](../../src/main/java/cn/aeth520/yuki/runtime/CheckIndex.java) | 每玩家检查实例容器与事件分发器 |
| `MotionRunner` | [MotionRunner.java](../../src/main/java/cn/aeth520/yuki/motion/MotionRunner.java) | 每个移动包触发的预测入口 |
| `ClientWorld` | [ClientWorld.java](../../src/main/java/cn/aeth520/yuki/util/client/ClientWorld.java) | 由服务端数据包重建的客户端世界镜像 |
| `Reaction` | [Reaction.java](../../src/main/java/cn/aeth520/yuki/api/events/Reaction.java) | 事件三态：IGNORE / INTERRUPT / INTERRUPT_AND_REPORT |

---

## 阅读建议

- 先读 **01 / 02**，建立「插件如何启动、服务如何装配」的整体认识。
- 想改检测逻辑：读 **03 / 04 / 05**，再对照 `check` 中的具体类。
- 想改发包/世界镜像：读 **06 / 07**。
- 想改文案/惩罚/数据库：读 **08 / 09 / 10**。
- 想接第三方插件或写扩展：读 **12**。

> 仓库根目录的 [AGENT.md](../../AGENT.md) 记录了开发硬约束（攻击判定、异步事件、版本门控、材质双写等），修改代码前必读；本 Wiki 侧重结构说明，两者互补。
