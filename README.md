<div align="center">
 <h1>Yuki</h1>
 <p><a href="./README.md">简体中文</a> | <a href="./README_EN.md">English</a></p>

 <div>
  <a href="https://github.com/Aeth520/Yuki/actions/workflows/build.yml">
   <img alt="Build" src="https://img.shields.io/github/actions/workflow/status/Aeth520/Yuki/build.yml?style=flat&logo=github&label=build"/>
  </a>&nbsp;&nbsp;
  <a href="https://github.com/Aeth520/Yuki/releases">
   <img alt="Version" src="https://img.shields.io/github/v/release/Aeth520/Yuki?style=flat&logo=github&label=version"/>
  </a>&nbsp;&nbsp;
  <a href="https://github.com/Aeth520/Yuki/releases">
   <img alt="Downloads" src="https://img.shields.io/github/downloads/Aeth520/Yuki/total?style=flat&logo=github&label=downloads"/>
  </a>&nbsp;&nbsp;
  <a href="./LICENSE">
   <img alt="License" src="https://img.shields.io/github/license/Aeth520/Yuki?style=flat&label=license"/>
  </a>&nbsp;&nbsp;
  <a href="https://github.com/Aeth520/Yuki">
   <img alt="Java" src="https://img.shields.io/badge/java-17%2B-blue?style=flat&logo=openjdk"/>
  </a>
 </div>
 <br>
</div>

Yuki 是一款基于 PacketEvents 的服务端 Minecraft 反作弊，核心是一个 1:1 复刻客户端移动物理的预测引擎。

它在服务端把客户端会做的那套移动、物理、流体和载具运算重算一遍，逐 tick 与玩家实际上报的位置比对；对得上就放行，对不上再往下查是哪个轴、差了多少。支持 Minecraft 1.8–26.4，ViaVersion 转发的低版本客户端同样覆盖。

预测引擎衍生自 [GrimAC](https://github.com/GrimAnticheat/Grim)，随上游一并按 GPL-3.0 授权；检查、存储、命令和 API 层是独立实现。

## 下载

- 发布版本：[Releases](https://github.com/Aeth520/Yuki/releases)
- 每次提交的构建产物：[Actions](https://github.com/Aeth520/Yuki/actions/workflows/build.yml)（Artifacts，未发布）

## 环境要求与安装

- Java 17 或更高
- Paper / Spigot（推荐 Paper；Spigot 系没有 `TickEndEvent`，计时会粗一点）
- 服务端 1.8 – 26.4；用 ViaVersion 时装在**后端**，不要装代理端
- PacketEvents 已内置，不需要另外装

把 [Releases](https://github.com/Aeth520/Yuki/releases) 里的 `Yuki-<version>.jar` 放进 `plugins/` 目录，启动后配置会生成在 `plugins/Yuki/` 下。Java 版本冲突、启动参数和平台差异见 [编译与部署](docs/wiki/14-build-run-deploy.md)。

## 资源

- [Code Wiki](docs/wiki/README.md)：架构、启动生命周期、检查系统、预测引擎、世界镜像、存储、命令、API
- [检查一览](docs/wiki/16-checks.md)：248 项检查的完整清单与分组
- [首轮实测清单](docs/首轮实测清单.md)：按优先级排的验证步骤与反馈格式
- [问题反馈](https://github.com/Aeth520/Yuki/issues)

## 为什么是 Yuki

### 移动预测引擎

* 1:1 复刻客户端可行移动：行走、疾跑、跳跃、游泳、击退、蜘蛛网、气泡柱，以及船、猪、炽足兽等载具
* 1.13+ 与 1.12- 的客户端和服务端组合都覆盖，碰撞处理顺序按客户端版本走
* 边界盒按版本还原：1.7–1.8 玩家的单块玻璃板是 `+`，1.9+ 是 `*`；ViaVersion 转发下同样按客户端版本处理
* 客户端版本里不存在的方块（含水方块、新版本方块）按 ViaVersion 的替换块处理
* 判定问的是「这一 tick 的位置在物理上可不可能」，而不是「速度超没超阈值」，误判更少，告警也能说清差在哪

### 全版本覆盖

* 1.8.8 到 26.4 服务端实测可启动
* ViaVersion / ViaBackwards / ViaRewind 的协议转换流量按客户端版本判定
* 版本门控、碰撞箱与材质差异集中在协议层，检测逻辑不为版本分叉

### 异步数据包处理

* 移动与战斗检查跑在 Netty 线程上，不占主线程 tick
* Bukkit 侧事件按单主线程模型处理，线程边界写在 [07-protocol-listeners.md](docs/wiki/07-protocol-listeners.md)
* 单条检查耗时、TPS、MSPT 都能用 `/yuki perf` 看

### 世界镜像与延迟补偿

* 每个玩家一份由数据包重建的世界镜像：区块、方块、实体、背包
* 世界变化按事务队列延迟到玩家可见时再生效，站在被挖掉的方块上不会误判
* 回弹走传送快照加事务确认，确认没到就不放开移动

### 误判控制

* 248 项检查里有 100 项标了 `experimental`，默认不参与判定；其余还要被惩罚组引用才会跑，默认配置下实际生效 128 项
* 免检权限、缓解措施、回弹可以分别开关
* 告警默认节流，verbose 与 alerts 同开时同一条告警只发一份

## 命令与权限

主命令 `/yuki`，别名 `/yk`。完整子命令、参数和权限节点见 [11-commands.md](docs/wiki/11-commands.md)。

| 命令 | 说明 |
|------|------|
| `/yuki alerts` | 开/关告警 |
| `/yuki verbose` | 开/关详细信息 |
| `/yuki spectate <player>` | 旁观玩家 |
| `/yuki setback <player>` | 手动回弹 |
| `/yuki perf` | TPS / MSPT / 单检查耗时 |
| `/yuki history <player>` | 违规历史 |
| `/yuki dump` | 导出诊断信息 |
| `/yuki features` | 功能开关 |

| 权限 | 说明 | 默认 |
|------|------|------|
| `yuki.staff` | 员工命令权限 | op |
| `yuki.exempt` | 豁免所有检查 | op |
| `yuki.exempt.setback` | 豁免回弹 | false |
| `yuki.exempt.highpingkick` | 豁免高延迟踢出 | op |

## 配置

| 文件 | 说明 |
|------|------|
| `settings.yml` | 主配置：语言、输出、功能开关、缓解措施 |
| `check.yml` | 检查参数 |
| `punishments.yml` | 惩罚组与命令 |
| `messages.yml` | 消息文本 |
| `database.yml` | 数据库连接 |
| `models/rotation-model.json` | 旋转检测的模型权重，改完 `/yuki reload` 生效 |

数据库支持 SQLite、MySQL、H2、MongoDB，默认 SQLite 开箱即用；也可以用 `BackendRegistry` 接自己的后端。配置项说明见 [08-config-i18n.md](docs/wiki/08-config-i18n.md) 与 [09-punishment-alerts.md](docs/wiki/09-punishment-alerts.md)。

## 从源码构建

```bash
git clone https://github.com/Aeth520/Yuki.git
cd Yuki
./gradlew build
```

产物在 `build/libs/Yuki-<version>.jar`。默认只打包 SQLite 驱动，其他数据库在构建时指定：

```bash
./gradlew build -PdbDrivers=mysql,mongodb
```

## 致谢

以下项目是 Yuki 参考或建立在其之上的，建议一并关注上游的检测与兼容性修复：

- [PacketEvents](https://github.com/retrooper/packetevents)：数据包事件框架
- [GrimAC](https://github.com/GrimAnticheat/Grim)：预测引擎的基础架构，GPL-3.0 上游
- [Intave](https://github.com/intave/Intave)：检测思路参考。源码公开可读，但采用 [PolyForm Perimeter 1.0.0](https://polyformproject.org/licenses/perimeter/1.0.0) 许可证（非开源许可证，限制再分发和并入其他产品），不能按开源依赖并入

## 许可证

以 GNU General Public License v3.0 发布，全文见 [LICENSE](./LICENSE)。

预测引擎部分衍生自 [GrimAC](https://github.com/GrimAnticheat/Grim)，按 GPL-3.0 的要求，这部分衍生代码同样以 GPL-3.0 授权，对应源码即本仓库。

## 链接

- [GitHub 仓库](https://github.com/Aeth520/Yuki)
- [问题反馈](https://github.com/Aeth520/Yuki/issues)
- [更新日志](./CHANGELOG.md)
