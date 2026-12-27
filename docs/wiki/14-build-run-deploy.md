# 14 · 构建、运行与部署

本章覆盖「从源码到可运行 jar，再到服务器上跑起来」的完整链路。

---

## 1. 环境要求

| 项目 | 要求 |
|------|------|
| 构建 | JDK（能运行 Gradle 与 Manifold 注解处理器） |
| 编译目标 | Java 17（`build.gradle.kts` 的 `sourceCompatibility/targetCompatibility`） |
| 运行时 | **Java 17+**（`BukkitPlatform.checkJavaVersion()` 硬性校验，低于 17 会在 3 秒后自动卸载插件） |
| 服务端 | Paper / Spigot（`api-version: 1.13`，`load: POSTWORLD`） |
| 插件版本 | `26.12.10` |

`java.version` 解析同时兼容 `1.x` 与 `x.y.z` 两种格式；`majorVersion < 17` 即判定不满足。

---

## 2. 本地构建

```powershell
# 仓库根目录
.\gradlew.bat build --console=plain

# 只跑单元测试（惩罚配置完整性 / 检查名匹配 / 注册表声明 / 命令解析）
.\gradlew.bat test --console=plain

# 或跳过测试，只出 jar
.\gradlew.bat build -x test
```

产物：

| 文件 | 说明 |
|------|------|
| `build/libs/Yuki-26.12.10.jar` | shadowJar，**部署用**（依赖已重定位进包） |
| `build/libs/Yuki-26.12.10-plain.jar` | 普通 jar（`archiveClassifier = "plain"`），不含依赖重定位 |

`tasks.build` 依赖 `shadowJar`，因此 `build` 一定会产出可部署 jar。

### 构建期注意

- `build.gradle.kts` 顶部 `devBuild = true` 会打印警告（版本信息泄露提示）；发布前可改为 `false`。
- `processResources` 会展开 `plugin.yml` 中的 `version: ${version}`。
- 仓库根目录的两个本地 jar 是必需依赖：
  - `packetevents-spigot-2.15.1.jar`
  - `ViaVersion-5.13.2.jar`

  它们通过 `implementation(files(...))` / `compileOnly(files(...))` 引入，缺失会直接导致编译失败。

---

## 3. 数据库驱动裁剪

默认只打包 SQLite 驱动；其余驱动按需引入：

```powershell
# 例如同时打包 mysql 与 mongodb
.\gradlew.bat build -PdbDrivers=mysql,mongodb

# 全部
.\gradlew.bat build -PdbDrivers=sqlite,mysql,h2,mongodb
```

逻辑（`build.gradle.kts`）：

```kotlin
val dbDrivers = (project.findProperty("dbDrivers") as String? ?: "sqlite")
    .split(",").map { it.trim().lowercase() }.toSet()

compileOnly(sqlite/mysql/h2/mongodb)         // 始终可编译
if ("sqlite" in dbDrivers)  implementation(sqlite)
if ("mysql" in dbDrivers || "mariadb" in dbDrivers) implementation(mysql)
if ("h2" in dbDrivers)      implementation(h2)
if ("mongodb" in dbDrivers) implementation(mongodb)
```

注意：

- `mariadb` 与 `mysql` 共用 `mysql-connector-j`。
- 未打包的驱动在运行时不可用，`StorageBootstrap` 会降级到 SQLite；MongoDB 会打印明确的重新构建提示。

---

## 4. Shadow 打包与重定位

`shadowJar` 配置：

- 文件名固定为 `Yuki-${version}.jar`。
- `manifest` 写入 `paperweight-mappings-namespace = "mojang"`。
- 所有第三方包统一重定位到 `cn.aeth520.libs.*`（完整表见 [15-dependencies.md](15-dependencies.md)）。
- `mergeServiceFiles()` 合并 `META-INF/services`。
- 排除 `assets/mappings`、`META-INF/**`、`org/slf4j/**`，避免与服务器自带 SLF4J 冲突。
- `maven-publish` 发布的是 shadowJar 产物。

重定位的意义：避免与服务器上其他插件携带的同名库（PacketEvents、Kyori、fastutil 等）产生类冲突。

---

## 5. 部署步骤

1. 将 `Yuki-26.12.10.jar` 放入服务端 `plugins/`。
2. 启动服务器，首次启动会生成 `plugins/Yuki/`：
   ```
   plugins/Yuki/
     settings.yml
     messages.yml
     check.yml
     punishments.yml
     database.yml
     data.sqlite          # 默认 SQLite
   ```
3. 按需修改配置（语言、告警、惩罚、数据库）。
4. 重启或 `/yuki reload` 使配置生效。

### 依赖插件（可选）

`plugin.yml` 声明 `softdepend`：`ViaVersion`、`ViaBackwards`、`ViaRewind`、`PlaceholderAPI`、`MythicMobs`、`MyPet`。

- 装了 Via 系列：`api-version: 1.13` 才能让低版本客户端正常进入并接受协议转换。
- 装了 PlaceholderAPI：`%server%` 等变量可与其他插件互通。

---

## 6. 验证清单

| 步骤 | 命令 | 预期 |
|------|------|------|
| 插件启用 | 控制台 | 打印 Logo 与各 Manager 初始化日志 |
| 版本信息 | `/yuki info` | 显示 `26.12.10`、Java、服务端版本 |
| 检查加载 | `/yuki controlcheck`（补全） | 能看到检查的配置名列表 |
| 告警 | `/yuki alerts` | 切换后能收到告警 |
| 性能 | `/yuki perf` | 输出 TPS/MSPT 与最慢检查 |
| 面板 | `/yuki gui` | 打开反作弊面板，可按分类浏览与切换检查 |
| 存储 | `/yuki history <玩家>` | 有 `[save]` 记录时可查到 |
| 诊断 | `/yuki dump` | 生成 JSON 诊断文件 |

---

## 7. 排障

### 插件加载后被卸载

控制台出现：

```
You are using Java <version>. Yuki requires Java 17 or higher.
The plugin will disable in 3 seconds!
```

→ 升级服务端 JVM 到 17+。注意 1.17 以下的老服务端官方只支持到 Java 16，
  实测 Spigot / PandaSpigot 1.8.8、Spigot 1.9.4、Paper 1.12.2 用 Java 17 启动可以正常运行；
  Paper 1.16.5 及更早版本自带启动器硬检查（`Only up to Java 16 is supported`），这类服务端请改用对应 Spigot 端。

### 已实测启动通过的服务端矩阵

| 服务端 | 启动所用 Java | 结果 |
|--------|--------------|------|
| PandaSpigot 1.8.8 | 17 | 正常，`TickEndEvent：可用` |
| Spigot 1.9.4 | 17 | 正常，`TickEndEvent：不可用` |
| Paper 1.12.2 | 17 | 正常，`TickEndEvent：不可用` |
| Paper 1.17.1 | 17 | 正常 |
| Paper 1.20.4 | 17 | 正常 |
| Paper 1.20.6 | 21 | 正常 |
| Paper 1.21.7 | 21 | 正常 |
| Paper 1.21.11 | 21 | 正常 |
| Paper 26.3 | 25 | 正常（PE 2.13.0 在此版本会被 PacketEvents 主动禁用，2.14.0 已修复） |
| Paper 26.4.1 | 26 | 正常（PE 2.15.1 最高识别 26.4.0，26.4.1 会打印一条「不支持该版本」提示后按 26.4 处理；ViaVersion 5.13.2 加载后正确识别服务端为 `26.4.1 (779)`） |

以上均无 `Exception` / `NoClassDefFoundError` / `NoSuchMethodError` / `Unsupported server version`。
Paper 1.13.x 的 paperclip 只接受 Java ≤12，无法用 Java 17 启动，故未纳入矩阵（非 Yuki 限制）。


### 数据库连接失败

- SQLite：确认 `plugins/Yuki/` 可写。
- MySQL：确认 `database-manager.mysql.*` 与网络；驱动版本 < 8.0.28 时自动走 `useSSL=false`。
- MongoDB：确认构建时带了 `-PdbDrivers=mongodb`，否则会捕获 `NoClassDefFoundError` 并降级。

### 误判/回弹过多

- 检查 `function.lag-track.tick`（默认 50ms）：服务器卡顿时降低灵敏度或开启 `setback: false`。
- 检查 `mitigates.*` 是否过度干预。
- 用 `/yuki verbose` + 悬停详情查看具体偏移。
- 用 `check.yml` 调整 `threshold` / `decay` / `setback-vl`。

### 1.17+ 重复包误判

`mitigates.duplicate.ignore` 控制「只旋转的重复 flying 包是否忽略旋转」；`PreViaDispatch` 会标记 `lastPacketWasOnePointSeventeenDuplicate`。

### ViaVersion 管道顺序

`ViaPipelineEnforcer` 与 `hooks/*` 负责校准；若出现 `PRE_VIA_PACKET` 阶段状态错乱，先确认 Via 加载顺序与 `load: POSTWORLD` 未被其他插件破坏。

### 插件列表泄露

`function.command-blocker.*` 可拦截包含反作弊插件名的命令，并注入 `fake-plugins-add` 伪插件名。`function.command-blocker.hide-declare-commands`（默认开）会直接从 `DECLARE_COMMANDS` 命令树里摘除本插件节点——客户端 `/` 补全基于这棵树，只过滤 `TAB_COMPLETE` 响应并不足以隐藏命令名。

### 大服性能

可见实体很多时，移动预测里「未建模实体偏差」的补偿会失真。`function.performance.enable` 开启后，玩家附近实体数超过 `function.performance.max-entities`（默认 80）时，该补偿项按 `function.performance.tolerance`（默认 1.5）放宽；未开启或未达阈值时行为与原先一致，检查判定阈值不受影响。

### 面板

`/yuki gui`（`yuki.commands.gui`）按移动 / 战斗 / 玩家 / 杂项分类浏览检查，左键切换启用状态、右键重置违规值与缓冲区。外观由 `menu/zh.yml`、`menu/en.yml` 定义，文件缺失或损坏时回退内置默认值。

---

## 8. 构建输入与不入库内容

`settings.gradle.kts` 只包含根项目 `Yuki`。仓库根目录的 `packetevents-spigot-2.15.1.jar` 与 `ViaVersion-5.13.2.jar` 是**必需的构建输入**（`files(...)` 引用），CI 必须一并获取。

以下内容不入库（见 `.gitignore`）：`build/`、`.gradle/`、`.idea/`、`anticheat/`（第三方反作弊参考 jar/反编译源码）、`aes.key` 等本地敏感文件，以及 `.smoke/`、`.tmp/`、`.tmp-build.log`、`.tmp-test.log` 这些本地测试与临时分析产物。

### CI

`.github/workflows/build.yml` 在 `master` 与 `rewrite/**` 的 push / PR 上跑：JDK 17 → `./gradlew test` → `./gradlew shadowJar` → 校验 jar 内含 `plugin.yml` 与 `assets/mappings/`（内置 PacketEvents 的方块状态映射，缺了运行期解析不出方块）→ 上传 `Yuki-jar`。测试失败时额外上传 `build/reports/tests/test` 报告。

---

## 9. 发布流程建议

1. `devBuild = false`（去除泄露警告）。
2. `.\gradlew.bat clean build`。
3. 校验 `build/libs/Yuki-26.12.10.jar` 内 `plugin.yml` 的 `version` 已展开为 `26.12.10`。
4. 在测试服验证：启动日志无报错、`/yuki info`、`/yuki perf`、一次 `[save]` 落库、一次告警显示。
5. 附带说明「默认仅 SQLite 驱动；需要 MySQL/MongoDB 请使用对应构建参数」。
