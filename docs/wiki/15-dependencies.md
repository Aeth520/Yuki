# 15 · 依赖关系与打包重定位

本篇汇总 Yuki 的全部外部依赖、内部模块耦合方向、运行时可选的软依赖，以及 Shadow 打包时的重定位规则。

> 事实来源：[build.gradle.kts](../../build.gradle.kts)、[plugin.yml](../../src/main/resources/plugin.yml)。

---

## 15.1 依赖分层总览

Yuki 的依赖分为四层，理解这四层是排查 `NoClassDefFoundError` / `ClassCastException` 的关键。

| 层级 | 含义 | 是否进入 jar | 典型依赖 |
|------|------|--------------|----------|
| L1 内置运行时 | 必须随插件分发，shadow 打包并重定位 | 是 | PacketEvents、Configuralize、HikariCP、ORMLite、fastutil、QLExpress、Adventure、FastInv、commons-lang3、commons-lang、commons-math3、snakeyaml |
| L2 按需内置 | 由 `-PdbDrivers` 开关决定是否打包 | 条件 | sqlite-jdbc / mysql-connector-j / h2 / mongodb-driver-sync |
| L3 服务器提供 | 服务端 classpath 已有，插件只编译期引用 | 否（`compileOnly`） | Paper/Bukkit API、Guava、SLF4J、Netty、BungeeCord API、jsr305、JetBrains annotations |
| L4 可选 Hook | 仅当对应插件存在时才生效 | 否（`compileOnly`） | ViaVersion、Floodgate、PlaceholderAPI、MythicMobs |
| L5 编译期工具 | 不进入产物，仅参与编译 | 否 | Lombok、Manifold |

```
                 ┌────────────────────────────┐
                 │        Yuki-26.12.8.jar     │
                 │  cn.aetheris.yuki.*        │
                 │  cn.aetheris.libs.*  (重定位)│
                 └────────────┬───────────────┘
                             │
        ┌────────────────────┼─────────────────────┐
        │                    │                     │
   L1 内置库           L2 数据库驱动          L3/L4 外部
   (必带)              (可选打包)             (服务器/hook 提供)
   PacketEvents        sqlite-jdbc            paper-api
   Configuralize       mysql-connector-j      guava / slf4j / netty
   HikariCP            h2                     ViaVersion / Floodgate
   ORMLite             mongodb-driver-sync    PlaceholderAPI / MythicMobs
   fastutil / QLExpress                       bungeecord-api
```

---

## 15.2 L1：打包进产物的运行时依赖

声明位置：[build.gradle.kts#L46-L64](../../build.gradle.kts#L46-L64)、[#L74-L77](../../build.gradle.kts#L74-L77)。

| 依赖 | 版本 | 用途 | 使用位置 |
|------|------|------|----------|
| `packetevents-spigot` | 2.14.0（本地 jar） | 数据包收发框架，所有协议层监听的基础 | `functionality/PacketEventsManager`、`listener/packets/**` |
| `fr.mrmicky:FastInv` | 3.1.1 | 轻量 GUI 菜单库 | `util/inventory/menu/**`、部分命令界面 |
| `com.alibaba:QLExpress` | 3.3.4 | 表达式引擎，用于配置中的条件/数值表达式 | 惩罚与检查配置的条件求值 |
| `net.kyori:adventure-api` | 4.23.0 | 文本组件模型 | 消息渲染 |
| `net.kyori:adventure-text-serializer-plain` | 4.23.0 | 纯文本序列化 | 消息输出 |
| `net.kyori:adventure-text-serializer-legacy` | 4.23.0 | `§` 传统颜色码序列化 | 告警/日志文本 |
| `org.apache.commons:commons-lang3` | 3.18.0 | 字符串/校验工具（`Validate`、`StringUtils`） | `Yuki.java`、全局 |
| `it.unimi.dsi:fastutil-core` | 8.5.15 | 高性能原始类型集合（`Long2ObjectMap` 等）；core 只含常用类型族 | `CompensatedWorld`、缓存结构 |
| `commons-lang:commons-lang` | 2.6 | 旧版 commons-lang（部分历史代码引用） | 少量遗留调用 |
| `org.apache.commons:commons-math3` | 3.6.1 | 统计/分布计算 | 数学与检测统计 |
| `com.zaxxer:HikariCP` | 6.3.0 | JDBC 连接池 | `OrmLiteDatabaseManager` |
| `com.j256.ormlite:ormlite-core` | 6.1 | ORM 核心 | 实体映射 `CheckInfo`、`Violation` |
| `com.j256.ormlite:ormlite-jdbc` | 6.1 | ORM JDBC 后端 | 同上 |
| `org.yaml:snakeyaml` | 2.4 | YAML 解析（Configuralize 的底层） | 配置加载 |
| `github.scarsz:configuralize` | 1.4.1 | `DynamicConfig` 动态配置框架 | `ConfigManager` |

**注意**：`configuralize` 显式排除传递依赖 `org.yaml:snakeyaml`，由项目自己声明 2.4 版本，避免版本分裂。

```kotlin
implementation("github.scarsz:configuralize:1.4.1") {
    exclude(group = "org.yaml", module = "snakeyaml")
}
```

---

## 15.3 L2：数据库驱动按需打包

默认 `dbDrivers = "sqlite"`，即只打包 SQLite 驱动；其他驱动只有在显式传参时才进入 jar。

SQLite 驱动的本地库（`org/sqlite/native/`）在打包时只保留实际部署平台：`Linux/x86_64`、`Linux/aarch64`、`Linux-Musl/x86_64`、`Windows/x86_64`、`Mac/x86_64`、`Mac/aarch64`；Android、FreeBSD、Linux 32 位与 ARMv6/v7、ppc64、riscv64、Windows x86/ARM 的本地库被排除。在这些平台上使用 SQLite 后端需要自行构建包含对应本地库的版本。

```kotlin
val dbDrivers = (project.findProperty("dbDrivers") as String? ?: "sqlite")
    .split(",").map { it.trim().lowercase() }.toSet()

// 编译期始终可见（保证代码可编译）
compileOnly("org.xerial:sqlite-jdbc:3.50.2.0")
compileOnly("com.mysql:mysql-connector-j:9.1.0")
compileOnly("com.h2database:h2:2.3.232")
compileOnly("org.mongodb:mongodb-driver-sync:5.3.0-beta0")

// 运行期按需打包
if ("sqlite" in dbDrivers) implementation("org.xerial:sqlite-jdbc:3.50.2.0")
if ("mysql" in dbDrivers || "mariadb" in dbDrivers) implementation("com.mysql:mysql-connector-j:9.1.0")
if ("h2" in dbDrivers) implementation("com.h2database:h2:2.3.232")
if ("mongodb" in dbDrivers) implementation("org.mongodb:mongodb-driver-sync:5.3.0-beta0")
```

| `-PdbDrivers` 取值 | 实际打入的驱动 | 说明 |
|--------------------|----------------|------|
| 缺省（不传） | sqlite-jdbc | 最常用，零配置 |
| `sqlite` | sqlite-jdbc | 同上 |
| `mysql` | mysql-connector-j | MariaDB 复用 MySQL 驱动 |
| `mariadb` | mysql-connector-j | 与 `mysql` 等价 |
| `h2` | h2 | 内存/文件嵌入式 |
| `mongodb` | mongodb-driver-sync（含 bson 传递依赖） | 文档型存储 |
| 组合（`mysql,mongodb`） | 两者都打 | 逗号分隔，大小写不敏感 |

**降级行为**：驱动缺失时后端不可用，`ViolationDatabaseManager.resolveType` 会把 `h2/sqlite/mysql/mariadb` 统一映射到 SQLite 后端，并在控制台提示。详见 [10-storage.md](10-storage.md#2-启动与类型解析)。

---

## 15.4 L3：服务器提供（compileOnly）

这些类在编译期存在、运行期由服务端或 JVM 提供，**不得**打包，否则会与服务器自带版本冲突。

| 依赖 | 版本 | 提供方 |
|------|------|--------|
| `io.papermc.paper:paper-api` | 1.20.4-R0.1-SNAPSHOT | 服务端（Paper/Spigot 兼容层） |
| `com.google.guava:guava` | 33.4.8-jre | 服务端 |
| `org.slf4j:slf4j-api` | 2.0.17 | 服务端（Shadow 额外 `exclude("org/slf4j/**")` 双保险） |
| `io.netty:netty-all` | 4.1.85.Final | 服务端（Netty 管道） |
| `net.md-5:bungeecord-api` | 1.21-R0.3 | BungeeCord/Velocity 代理环境 |
| `com.google.code.findbugs:jsr305` | 3.0.2 | `javax.annotation.Nullable` 等注解 |
| `org.jetbrains:annotations` | 24.1.0 | `@NotNull` / `@Nullable` 注解 |

**SLF4J 特别说明**：服务端同时提供 SLF4J API 与 provider。插件若自带一份 API 会产生 `NOP` 警告或绑定冲突，因此 `shadowJar` 中显式排除 `org/slf4j/**`（见 [build.gradle.kts#L177](../../build.gradle.kts#L177)）。

---

## 15.5 L4：可选 Hook 与本地 jar

| 依赖 | 版本 | 对应插件 | 代码侧接入 |
|------|------|----------|------------|
| `ViaVersion-5.10.1-SNAPSHOT.jar` | 本地 jar | ViaVersion / ViaBackwards / ViaRewind | `ViaVersionCompatListener`、`PreViaCheckManagerListener` |
| `org.geysermc.floodgate:api` | 2.2.4-SNAPSHOT | Floodgate（基岩版玩家识别） | 基岩版检查分支、`check/impl/bedrock` |
| `me.clip:placeholderapi` | 2.11.6 | PlaceholderAPI | 告警/消息变量 |
| `io.lumine:Mythic-Dist` | 5.6.1 | MythicMobs | 实体来源判定 |
| `MyPet`（无编译期依赖） | — | MyPet | 仅 `softdepend` 声明，运行时反射/存在性判断 |

**本地 jar 说明**：`packetevents-spigot-2.14.0.jar` 与 `ViaVersion-5.10.1-SNAPSHOT.jar` 必须放在仓库根目录，`files(...)` 直接从磁盘解析，CI 环境需一并提交或下载。详见 [14-build-run-deploy.md](14-build-run-deploy.md#1-环境要求)。

**Via 管道优先级**：Via 存在时，数据包先经 `PreViaCheckManagerListener` 再进入主检查管线；Via 不存在时该监听器不会被注册，移动预测仍可工作，但跨版本协议差异检测会退化。

---

## 15.6 L5：编译期工具

| 工具 | 版本 | 作用 |
|------|------|------|
| Lombok（`io.freefair.lombok`） | 8.10.2 | `@Getter`/`@Setter`/`@RequiredArgsConstructor` 等 |
| Manifold | 2025.1.24 | 扩展方法、属性访问、参数默认值、集合增强 |

Manifold 的 `compileOnly` / `annotationProcessor` 分组：

```kotlin
compileOnly("systems.manifold:manifold-ext-rt:2025.1.24")
compileOnly("systems.manifold:manifold-collections:2025.1.24")
compileOnly("systems.manifold:manifold-params-rt:2025.1.24")
compileOnly("systems.manifold:manifold-rt:2025.1.24")
annotationProcessor("systems.manifold:manifold-ext:2025.1.24")
annotationProcessor("systems.manifold:manifold-strings:2025.1.24")
annotationProcessor("systems.manifold:manifold-params:2025.1.24")
annotationProcessor("systems.manifold:manifold-collections:2025.1.24")
annotationProcessor("systems.manifold:manifold:2025.1.24")
```

Manifold 的输出是字节码增强，**不是运行时库**；`-rt` 系列仅用于编译。因此产物中不存在 `systems.manifold` 包。这带来一个隐性约束：任何 IDE 之外的编译（如纯 `javac`）都无法通过，必须使用 Gradle + Manifold 插件。

---

## 15.7 Java 模块与编译参数

```kotlin
tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    options.isFork = true
    options.isIncremental = true
    options.compilerArgs.addAll(listOf("--add-modules", "jdk.incubator.vector"))
}
```

| 项 | 值 | 影响 |
|----|----|------|
| `sourceCompatibility` | 17 | 语法与 API 上限为 Java 17 |
| `targetCompatibility` | 17 | 字节码版本 61 |
| `--add-modules jdk.incubator.vector` | 编译期启用 | `math/vector/SimdVector3` 等 SIMD 向量实现 |
| 运行时 JDK | **21+** | `BukkitPlatform.checkJavaVersion()` 硬校验；低于 21 会在 60 tick 后自动禁用插件 |
| `options.isFork` | true | 编译在独立 JVM 进程内执行，避免长编译栈溢出 |

> SIMD 类依赖 `jdk.incubator.vector`，该模块在 Java 17 是 incubator（`--add-modules jdk.incubator.vector` 已加在 `build.gradle.kts` 的编译参数里）。编译目标与运行时要求都是 **Java 17**。

---

## 15.8 仓库解析顺序

```kotlin
mavenLocal()
maven("https://maven.aliyun.com/repository/public")
maven("https://nexus.scarsz.me/content/repositories/releases") // Configuralize
maven("https://jitpack.io/")                                 // FastInv
maven("https://repo.papermc.io/repository/maven-public")
maven("https://papermc.io/repo/repository/maven-releases/")
maven("https://hub.spigotmc.org/nexus/content/repositories/snapshots/")
maven("https://repo.viaversion.com")
maven("https://mvn.lumine.io/repository/maven-public/")
maven("https://repo.aikar.co/content/groups/aikar/")
maven("https://repo.opencollab.dev/maven-releases/")
maven("https://repo.opencollab.dev/maven-snapshots/")
maven("https://repo.extendedclip.com/content/repositories/placeholderapi/")
maven("https://repo.booky.dev/releases/") { content { includeGroup("net.kyori") } }
maven("https://repo.convallyria.com/snapshots")
mavenCentral() // 最后
```

要点：

1. **阿里云镜像在最前**，覆盖大部分 Maven Central 组件，国内构建速度显著提升。
2. **`mavenCentral()` 放最后**，避免前置仓库解析过慢或 429 限流。
3. `repo.booky.dev` 用 `includeGroup("net.kyori")` 限定，仅用于获取特定 Kyori 版本，避免污染其他坐标。
4. 私有/小众仓库（scarsz、jitpack、lumine、opencollab、extendedclip、viaversion）各自承载一个生态，缺一不可。

---

## 15.9 运行期软依赖（softdepend）

[plugin.yml#L147-L155](../../src/main/resources/plugin.yml#L147-L155)：

```yaml
softdepend:
  - ViaVersion
  - ViaBackwards
  - ViaRewind
  - Geyser-Spigot
  - floodgate
  - PlaceholderAPI
  - MythicMobs
  - MyPet
```

| 插件 | 缺失时影响 | 存在时增强 |
|------|------------|------------|
| ViaVersion / ViaBackwards / ViaRewind | 跨版本客户端协议差异不校正，旧版本玩家检测精度下降 | 启用 `PreViaCheckManagerListener`，在 Via 转换前后分别采样 |
| Geyser-Spigot | 无法识别基岩版玩家，基岩专属检查不加载 | 基岩版移动/战斗模型适配 |
| floodgate | 无法按 Xbox Live 身份区分基岩玩家 | 与 Geyser 配合完成平台识别 |
| PlaceholderAPI | 告警/消息中的 `%placeholder%` 不被替换 | 变量系统扩展 |
| MythicMobs | MythicMobs 实体按普通实体处理 | 按自定义实体属性调整判定 |
| MyPet | 宠物实体按普通实体处理 | 宠物相关判定豁免/区分 |

`softdepend` 语义：Bukkit 保证这些插件**先于** Yuki 加载（若存在），但不会因缺失而阻止 Yuki 启用。因此所有 Hook 代码必须做存在性判断，不能假设类一定可加载。

> 注意：`load: POSTWORLD` 保证世界已加载；与 `softdepend` 组合后，Yuki 在「世界就绪 + 相关插件就绪」后才进入 `onEnable`。

---

## 15.10 Shadow 重定位表

目的：把所有第三方库搬到 `cn.aetheris.libs.*` 命名空间，避免与服务器或其他插件同名类冲突。

### 15.10.1 数据包与 UI

| 原包 | 重定位后 |
|------|----------|
| `io.github.retrooper.packetevents` | `cn.aetheris.libs.io.github.retrooper.packetevents` |
| `com.github.retrooper.packetevents` | `cn.aetheris.libs.com.github.retrooper.packetevents` |
| `fr.mrmicky.fastinv` | `cn.aetheris.libs.fr.mrmicky.fastinv` |
| `com.github.puregero` | `cn.aetheris.libs.com.github.puregero` |
| `okio` | `cn.aetheris.libs.okio` |

### 15.10.2 配置与序列化

| 原包 | 重定位后 |
|------|----------|
| `github.scarsz.configuralize` | `cn.aetheris.libs.github.scarsz.configuralize` |
| `org.yaml.snakeyaml` | `cn.aetheris.libs.org.yaml.snakeyaml` |
| `com.google.code.gson` | `cn.aetheris.libs.com.google.code.gson` |
| `org.json` | `cn.aetheris.libs.org.json` |
| `alexh` | `cn.aetheris.libs.alexh` |
| `net.kyori` | `cn.aetheris.libs.net.kyori` |

### 15.10.3 集合、数学与工具

| 原包 | 重定位后 |
|------|----------|
| `it.unimi.dsi.fastutil` | `cn.aetheris.libs.it.unimi.dsi.fastutil` |
| `org.apache.commons.lang3` | `cn.aetheris.libs.org.apache.commons.lang3` |
| `commons-lang` | `cn.aetheris.libs.org.apache.commons-lang` |
| `org.apache.commons.math3` | `cn.aetheris.libs.org.apache.commons.math3` |
| `assets.org.apache.commons.math3` | `cn.aetheris.libs.assets.org.apache.commons.math3` |
| `org.apache` | `cn.aetheris.libs.org.apache` |
| `org.intellij` | `cn.aetheris.libs.intellij` |
| `org.jetbrains` | `cn.aetheris.libs.org.jetbrains` |
| `javax.annotation` | `cn.aetheris.libs.javax.annotation` |
| `javassist` | `cn.aetheris.libs.javassist` |
| `com.ql.util` | `cn.aetheris.libs.com.ql.util`（QLExpress） |

### 15.10.4 数据库

| 原包 | 重定位后 |
|------|----------|
| `com.zaxxer.hikari` | `cn.aetheris.libs.com.zaxxer.hikari` |
| `com.zaxxer` | `cn.aetheris.libs.com.zaxxer` |
| `com.j256.ormlite` | `cn.aetheris.libs.com.j256.ormlite` |
| `org.bson` | `cn.aetheris.libs.org.bson` |
| `com.mongodb` | `cn.aetheris.libs.com.mongodb` |
| `com.mysql` | `cn.aetheris.libs.com.mysql` |
| `org.h2` | `cn.aetheris.libs.org.h2` |
| `org.xerial` | `cn.aetheris.libs.org.xerial` |

### 15.10.5 打包裁剪

```kotlin
mergeServiceFiles()                 // 合并 META-INF/services，保证 SPI 正常
exclude("assets/mappings")          // PacketEvents 新版映射资源，避免体积与冲突
exclude("META-INF/**")              // 签名与 MRJAR 版本化类文件
exclude("org/slf4j/**")             // 由服务器提供完整 SLF4J
```

| 规则 | 原因 |
|------|------|
| `mergeServiceFiles()` | 多个库各自声明 `META-INF/services/*`，不合并会被覆盖导致 `ServiceLoader` 失效（如 ORMLite、MongoDB 驱动） |
| `exclude("assets/mappings")` | PacketEvents 自带 NMS 映射，打包会显著增大体积且运行时用不到 |
| `exclude("META-INF/**")` | 排除 jar 签名（重定位后必然失效）与多版本 jar 的 `versions/` 类文件，防止 `UnsupportedClassVersionError` |
| `exclude("org/slf4j/**")` | 防止打包出第二份 SLF4J API，运行时出现 `NOPLogger` 警告 |

### 15.10.6 产物关系

```kotlin
tasks.jar { archiveClassifier.set("plain") }   // Yuki-26.12.8-plain.jar
tasks.build { dependsOn(tasks.shadowJar) }     // build 触发 shadowJar
tasks.shadowJar {
    archiveFileName.set("Yuki-${project.version}.jar") // 固定名，不含 classifier
    manifest { attributes["paperweight-mappings-namespace"] = "mojang" }
}
publishing.publications.create<MavenPublication>("maven") { artifact(tasks["shadowJar"]) }
```

| 文件 | 用途 | 是否可部署 |
|------|------|------------|
| `build/libs/Yuki-26.12.8.jar` | shadowJar，全部依赖内置并重定位 | **是**，唯一部署产物 |
| `build/libs/Yuki-26.12.8-plain.jar` | 普通 jar，仅插件自身类 | 否（缺依赖） |
| `build/libs/Yuki-26.12.8-sources.jar`（若开启） | 源码 | 否 |

`paperweight-mappings-namespace: mojang` 仅声明映射命名空间，用于 Paper 生态工具链识别，不影响 Bukkit 加载。

---

## 15.11 内部模块依赖方向

外部依赖之外，源码包之间也存在单向依赖。整体遵循「上层编排 → 下层能力」的分层，避免循环。

```
cn.aetheris.yuki
├── Yuki / Main / PluginLoader / RootService     ← 顶层装配
│      ↓
├── functionality/                                ← 管理器层（配置、检查、惩罚、存储门面）
│      ↓
├── listener/ (packets / bukkit)                  ← 入口层，调用 functionality
│      ↓
├── player/ (PlayerData / manager)                ← 玩家上下文，聚合检查与镜像
│      ↓
├── check/ (base / impl)                          ← 检测逻辑，依赖 predictionengine + util
│      ↓
├── predictionengine/                             ← 预测引擎，依赖 util.latency + math
│      ↓
├── util/ (latency / math / vector / lists / ...) ← 通用能力
│      ↓
├── api/ (events / storage / enums)               ← 对外契约（被上面各层引用）
└── platform/ / command/ / config/ / entity/      ← 横切支撑
```

关键约束：

1. `api/` 只定义契约，不反向依赖 `check/impl` 或 `functionality` 具体实现。
2. `util/` 是叶子层，除 `api/` 枚举外不依赖上层；`util.latency` 是特例，被 `predictionengine` 与 `player` 同时使用。
3. `check/impl/*` 可以依赖 `predictionengine`、`util`、`player`，但**不应**直接依赖 `functionality` 中的具体 Manager（通过 `PluginLoader` 获取）。
4. `functionality/` 可依赖下层一切，但不被下层直接 new；下层通过 `PluginLoader.INSTANCE` 反查。
5. `command/` 只依赖 `functionality` + `api`，不直接触碰 `check/impl`。

> 循环依赖风险点：`PluginLoader` 作为服务定位器被几乎所有层引用，它本身只持有字段。新增字段时应保持「只存不建」，构造逻辑放在 `RootService`。

---

## 15.12 依赖冲突排查清单

| 现象 | 可能原因 | 处理 |
|------|----------|------|
| `NoClassDefFoundError: cn/aetheris/libs/...` | shadowJar 未重新构建，或部署了 `-plain.jar` | 重新 `shadowJar`，确认部署文件名为 `Yuki-26.12.8.jar` |
| `ClassCastException` 涉及 `org.yaml.snakeyaml` | 服务器或其他插件带了旧版 snakeyaml，未被重定位 | 确认使用的是 shadowJar 而非 plain jar |
| `ServiceLoader` 找不到 JDBC 驱动 | `mergeServiceFiles()` 未生效或驱动未打包 | 检查 `-PdbDrivers` 是否包含目标驱动；确认 `META-INF/services` 合并 |
| 控制台 `SLF4J: No SLF4J providers were found` | jar 内混入第二份 SLF4J API | 确认 `exclude("org/slf4j/**")` 生效，清理构建缓存重打包 |
| `UnsupportedClassVersionError` | 服务器 JRE < 17 | 升级到 Java 17+；插件已在 `checkJavaVersion()` 中给出提示 |
| `NoSuchMethodError` 与 Paper API | `paper-api` 版本与服务器不匹配 | 对齐 `paper-api` 版本或改用 Spigot API 编译 |
| Via 相关类加载失败 | 服务器无 ViaVersion，但代码直接引用 | 所有 Via 调用必须做存在性判断（参考 `ViaVersionCompatListener`） |
| Mongo 驱动 `NoClassDefFoundError: org/bson/...` | 未打包 mongodb 驱动或其传递依赖 | 使用 `-PdbDrivers=mongodb` 构建 |
| 两个插件都打包了 PacketEvents 且未重定位 | 第三方插件未做重定位 | 本插件已重定位到 `cn.aetheris.libs.*`，冲突方需自行修复 |

---

## 15.13 依赖升级注意事项

| 依赖 | 升级风险 | 建议 |
|------|----------|------|
| PacketEvents | 包结构在 2.x 内部有变动，`io.github.retrooper` 与 `com.github.retrooper` 两套重定位都必须保留 | 升级后全量回归包监听器 |
| Configuralize | `DynamicConfig` API 变动会影响 5 个配置源 | 升级后校验 `ConfigManager.reload()` |
| ORMLite / HikariCP | 表结构与连接池参数兼容性 | 只在次要版本内升级 |
| fastutil | 影响 `CompensatedWorld` 的 `Long2ObjectMap` 行为 | 锁版本，避免隐式升级 |
| Manifold | 编译器与运行时 `-rt` 版本必须严格一致 | 四个坐标统一版本号 |
| Paper API | 跨版本 API 增删 | 跟随服务端主版本，勿随意跳大版本 |
| ViaVersion | 本地 jar，需与目标 Via 版本匹配 | 升级时同步替换根目录 jar |

---

## 15.14 依赖清单速查

```text
必须随包分发（implementation）
  packetevents-spigot 2.14.0 (local)
  fr.mrmicky:FastInv 3.1.1
  com.alibaba:QLExpress 3.3.4
  net.kyori:adventure-api / -text-serializer-plain / -text-serializer-legacy 4.23.0
  org.apache.commons:commons-lang3 3.18.0
  it.unimi.dsi:fastutil-core 8.5.15
  commons-lang:commons-lang 2.6
  org.apache.commons:commons-math3 3.6.1
  com.zaxxer:HikariCP 6.3.0
  com.j256.ormlite:ormlite-core / ormlite-jdbc 6.1
  org.yaml:snakeyaml 2.4
  github.scarsz:configuralize 1.4.1

数据库驱动（-PdbDrivers 控制）
  org.xerial:sqlite-jdbc 3.50.2.0
  com.mysql:mysql-connector-j 9.1.0
  com.h2database:h2 2.3.232
  org.mongodb:mongodb-driver-sync 5.3.0-beta0

服务器提供（compileOnly）
  io.papermc.paper:paper-api 1.20.4-R0.1-SNAPSHOT
  com.google.guava:guava 33.4.8-jre
  org.slf4j:slf4j-api 2.0.17
  io.netty:netty-all 4.1.85.Final
  net.md-5:bungeecord-api 1.21-R0.3
  com.google.code.findbugs:jsr305 3.0.2
  org.jetbrains:annotations 24.1.0

可选 Hook（compileOnly + softdepend）
  ViaVersion-5.10.1-SNAPSHOT (local)
  org.geysermc.floodgate:api 2.2.4-SNAPSHOT
  me.clip:placeholderapi 2.11.6
  io.lumine:Mythic-Dist 5.6.1

编译期工具
  Lombok 8.10.2
  Manifold 2025.1.24（ext/collections/params/strings/rt）
```

---

## 相关文档

- [14-build-run-deploy.md](14-build-run-deploy.md) — 构建命令、部署步骤、排障
- [10-storage.md](10-storage.md) — 数据库后端与驱动降级
- [07-protocol-listeners.md](07-protocol-listeners.md) — PacketEvents 与 Via 管道接入
- [02-lifecycle-bootstrap.md](02-lifecycle-bootstrap.md) — Hook 加载时机
