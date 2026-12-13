plugins {
    id("java")
    id("maven-publish")
    id("com.gradleup.shadow") version "8.3.0"
    id("io.freefair.lombok") version "8.10.2"
}

group = "cn.aetheris.yuki"
version = "26.12.9"
description = "An AntiCheat Plugin | Powered By Aetheris"

var devBuild = false

if (devBuild) {
    println("WARNING: Using dev build, don't leak it")
    println("WARNING: $description")
    println("WARNING: devBuild: $devBuild")
    println("WARNING: ver: $version")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

// freefair-lombok 的 generate*EffectiveLombokConfig 任务会生成一个 "effective config"
// 文件：写盘时用平台默认编码，读回时却按 UTF-8 解码。本项目位于含中文的路径
// （E:\服务器\Plugins\Yuki）下，于是写进去的 GBK 字节在 UTF-8 解码时抛
// MalformedInputException，构建直接失败。
//
// 本仓库并没有任何 lombok.config（生成物只有一行 "No 'lombok.config' found ..."），
// 这个任务对构建结果毫无贡献，因此关掉它。注解处理本身不受影响：
// Lombok 仍然通过 annotationProcessor 正常参与编译。
lombok {
    disableConfig.set(true)
}

repositories {
    mavenLocal()
    maven("https://maven.aliyun.com/repository/public") // 阿里云Maven仓库（优先，包含 Maven Central 镜像）
    // 特殊包优先的仓库
    maven("https://nexus.scarsz.me/content/repositories/releases") // Configuralize仓库 (github.scarsz:configuralize)
    maven("https://jitpack.io/") // JitPack仓库 (fr.mrmicky:FastInv 等)
    maven("https://repo.papermc.io/repository/maven-public")
    maven("https://hub.spigotmc.org/nexus/content/repositories/snapshots/") // Spigot仓库
    maven("https://repo.viaversion.com") // ViaVersion仓库
    maven("https://repo.aikar.co/content/groups/aikar/") // ACF仓库
    maven("https://repo.opencollab.dev/maven-releases/") // Floodgate（正式版）仓库
    maven("https://repo.opencollab.dev/maven-snapshots/") // Floodgate（快照版）仓库
    maven("https://repo.extendedclip.com/content/repositories/placeholderapi/")
    maven("https://repo.booky.dev/releases/") { content { includeGroup("net.kyori") } }
    maven("https://repo.convallyria.com/snapshots")
    mavenCentral() // Maven中央仓库 (放在最后，避免 429 影响前面的仓库解析)
}

dependencies {
    // 运行时需要的库（打包进 shadowJar，使构建产物自包含）
    implementation(files("packetevents-spigot-2.14.0.jar"))
    implementation("fr.mrmicky:FastInv:3.1.1")
    implementation("com.alibaba:QLExpress:3.3.4")
    implementation("net.kyori:adventure-text-serializer-plain:4.23.0")
    implementation("net.kyori:adventure-text-serializer-legacy:4.23.0")
    implementation("net.kyori:adventure-api:4.23.0")
    implementation("org.apache.commons:commons-lang3:3.18.0")
    // 只用 fastutil-core：全量 fastutil 会带上 12000+ 个未使用的 class（解压后约 58MB、
    // 压缩后约 20MB）。本插件实际只用到 doubles/ints/longs/objects 几个族，
    // 全部包含在 fastutil-core 内。注意 fastutil-core 不含 float 专用 Set
    // （FloatSet/FloatArraySet），Collisions#collectStepHeights 已改为不依赖它。
    implementation("it.unimi.dsi:fastutil-core:8.5.15")
    implementation("commons-lang:commons-lang:2.6")
    implementation("org.apache.commons:commons-math3:3.6.1")
    implementation("com.zaxxer:HikariCP:6.3.0")
    implementation("com.j256.ormlite:ormlite-core:6.1")
    implementation("com.j256.ormlite:ormlite-jdbc:6.1")
    implementation("org.yaml:snakeyaml:2.4")
    implementation("github.scarsz:configuralize:1.4.1") {
        exclude(group = "org.yaml", module = "snakeyaml")
    }

    // 数据库驱动按需打包：默认仅打包 SQLite（配置默认值）
    // 通过 -PdbDrivers=mongodb,h2 等指定需要打包的驱动
    val dbDrivers = (project.findProperty("dbDrivers") as String? ?: "sqlite")
        .split(",").map { it.trim().lowercase() }.toSet()
    compileOnly("org.xerial:sqlite-jdbc:3.50.2.0")
    compileOnly("com.mysql:mysql-connector-j:9.1.0")
    compileOnly("com.h2database:h2:2.3.232")
    compileOnly("org.mongodb:mongodb-driver-sync:5.3.0-beta0")
    if ("sqlite" in dbDrivers) implementation("org.xerial:sqlite-jdbc:3.50.2.0")
    if ("mysql" in dbDrivers || "mariadb" in dbDrivers) implementation("com.mysql:mysql-connector-j:9.1.0")
    if ("h2" in dbDrivers) implementation("com.h2database:h2:2.3.232")
    if ("mongodb" in dbDrivers) implementation("org.mongodb:mongodb-driver-sync:5.3.0-beta0")

    // 服务器提供或可选 hook（运行时由服务器 classpath 提供）
    compileOnly("com.google.guava:guava:33.4.8-jre")
    compileOnly("com.google.code.findbugs:jsr305:3.0.2") // javax.annotation.Nullable
    // SLF4J 必须随插件打包并 relocate：1.8–1.17 的服务端完全不提供 org.slf4j，
    // 而 HikariCP 6.x / ORMLite / PacketEvents 在类加载期就会引用 LoggerFactory。
    // 1.18+ 的 Paper 自带 slf4j 2.x，relocate 后可避免与服务器版本冲突（如旧版只有 1.7 API）。
    implementation("org.slf4j:slf4j-api:2.0.17")
    // 老服务端（1.8–1.17）没有 SLF4J provider，补一个 jdk14 实现（转 java.util.logging，
    // 正好被 Spigot 的日志系统接管），避免 "No SLF4J providers were found" 与日志丢失。
    implementation("org.slf4j:slf4j-jdk14:2.0.17")
    compileOnly("net.md-5:bungeecord-api:1.21-R0.3")
    compileOnly("me.clip:placeholderapi:2.11.6")
    compileOnly("org.jetbrains:annotations:24.1.0")
    compileOnly("org.geysermc.floodgate:api:2.2.4-SNAPSHOT")
    compileOnly("io.netty:netty-all:4.1.85.Final")
    compileOnly(files("ViaVersion-5.10.1-SNAPSHOT.jar"))
    // MythicMobs 通过反射接入（见 util/hook/MythicMobsReflect），不依赖其编译期 API，
    // 既避免 lumine 仓库不稳定导致的构建失败，也兼容 MythicMobs 4.x/5.x 的 API 差异。
    compileOnly("io.papermc.paper:paper-api:1.20.4-R0.1-SNAPSHOT")

    // Manifold 编译期处理器
    compileOnly("systems.manifold:manifold-ext-rt:2025.1.24")
    compileOnly("systems.manifold:manifold-collections:2025.1.24")
    compileOnly("systems.manifold:manifold-params-rt:2025.1.24")
    compileOnly("systems.manifold:manifold-rt:2025.1.24")
    annotationProcessor("systems.manifold:manifold-ext:2025.1.24")
    annotationProcessor("systems.manifold:manifold-strings:2025.1.24")
    annotationProcessor("systems.manifold:manifold-params:2025.1.24")
    annotationProcessor("systems.manifold:manifold-collections:2025.1.24")
    annotationProcessor("systems.manifold:manifold:2025.1.24")
    testAnnotationProcessor("systems.manifold:manifold-ext:2025.1.24")
    testAnnotationProcessor("systems.manifold:manifold:2025.1.24")
    testAnnotationProcessor("systems.manifold:manifold-params:2025.1.24")
    testAnnotationProcessor("systems.manifold:manifold-strings:2025.1.24")

    // 单元测试：只覆盖「编译通过、reload 不报错、运行时静默失效」的那部分逻辑
    // （checks: 匹配语法、commands: 解析、yml 组名与 @CheckData 的一致性）。
    // 检测算法本身依赖真实服务端与网络包，不在单测范围内。
    // 注意 paper-api 是 compileOnly，不会进入 test runtime classpath ——
    // 因此测试里绝不能 Class.forName 加载检查类，完整性测试改用 ASM 直接读字节码。
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("org.ow2.asm:asm:9.7")
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    options.isFork = true
    options.isIncremental = true
    options.compilerArgs.addAll(
        listOf(
            "--add-modules", "jdk.incubator.vector"
        )
    )
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "skipped", "failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

tasks.processResources {
    // 显式指定资源过滤编码。expand() 默认用 JVM 默认编码读源文件，而守护进程的
    // 默认编码在本机是 GBK（见 gradle.properties 的说明），plugin.yml 里的中文
    // 会被读坏：构建产物里 "主命令" 变成了 "主命?"。这里钉死 UTF-8，
    // 与源码里 options.encoding 的处理保持一致。
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}

// Prevent jar task from producing same filename as shadowJar (avoids Gradle implicit-dependency validation error)
tasks.jar {
    archiveClassifier.set("plain")
}

tasks.build {
    dependsOn(tasks.shadowJar)
}

// 发布到本地 Maven 仓库（~/.m2），方便其它插件以依赖方式引用。
// 原配置只声明了 publication 却没有 repositories，publish 任务没有目标。
publishing {
    publications {
        create<MavenPublication>("maven") {
            artifact(tasks["shadowJar"])
        }
    }
    repositories {
        maven {
            name = "localBuild"
            url = uri(layout.buildDirectory.dir("maven-repo"))
        }
    }
}

tasks.shadowJar {
    manifest {
        attributes["paperweight-mappings-namespace"] = "mojang"
    }

    archiveFileName.set("Yuki-${project.version}.jar")
    relocate("io.github.retrooper.packetevents", "cn.aetheris.libs.io.github.retrooper.packetevents")
    relocate("com.github.retrooper.packetevents", "cn.aetheris.libs.com.github.retrooper.packetevents")
    relocate("fr.mrmicky.fastinv", "cn.aetheris.libs.fr.mrmicky.fastinv")
    relocate("github.scarsz.configuralize", "cn.aetheris.libs.github.scarsz.configuralize")
    relocate("com.github.puregero", "cn.aetheris.libs.com.github.puregero")
    relocate("com.google.code.gson", "cn.aetheris.libs.com.google.code.gson")
    relocate("alexh", "cn.aetheris.libs.alexh")
    relocate("it.unimi.dsi.fastutil", "cn.aetheris.libs.it.unimi.dsi.fastutil")
    relocate("okio", "cn.aetheris.libs.okio")
    relocate("net.kyori", "cn.aetheris.libs.net.kyori")
    relocate("org.json", "cn.aetheris.libs.org.json")
    relocate("org.intellij", "cn.aetheris.libs.intellij")
    relocate("org.apache", "cn.aetheris.libs.org.apache")
    relocate("org.jetbrains", "cn.aetheris.libs.org.jetbrains")
    relocate("org.apache.commons.lang3", "cn.aetheris.libs.org.apache.commons.lang3")
    relocate("commons-lang", "cn.aetheris.libs.org.apache.commons-lang")
    relocate("com.zaxxer.hikari", "cn.aetheris.libs.com.zaxxer.hikari")
    relocate("assets.org.apache.commons.math3", "cn.aetheris.libs.assets.org.apache.commons.math3")
    relocate("org.apache.commons.math3", "cn.aetheris.libs.org.apache.commons.math3")
    relocate("org.bson", "cn.aetheris.libs.org.bson")
    relocate("com.mongodb", "cn.aetheris.libs.com.mongodb")
    relocate("org.yaml.snakeyaml", "cn.aetheris.libs.org.yaml.snakeyaml")
    relocate("javassist", "cn.aetheris.libs.javassist")
    relocate("com.j256.ormlite", "cn.aetheris.libs.com.j256.ormlite")
    relocate("javax.annotation", "cn.aetheris.libs.javax.annotation")
    relocate("com.zaxxer", "cn.aetheris.libs.com.zaxxer")
    relocate("com.mysql", "cn.aetheris.libs.com.mysql")
    relocate("org.h2", "cn.aetheris.libs.org.h2")
    relocate("org.xerial", "cn.aetheris.libs.org.xerial")
    relocate("com.ql.util", "cn.aetheris.libs.com.ql.util")
    relocate("org.slf4j", "cn.aetheris.libs.org.slf4j")
    mergeServiceFiles()
    // 注意：PacketEvents 的 assets/mappings/*.nbt 是运行期解析方块状态的必需资源，
    // 绝不能排除（早期这里有一行 exclude("assets/mappings")，它匹配不到
    // "assets/mappings/..." 前缀所以从未生效——保持现状，不要"修复"它）。
    // 只排除签名与 MRJAR 版本化产物；不能再整段排除 META-INF/**，
    // 否则 slf4j 的 META-INF/services 服务发现文件会丢失，provider 无法加载。
    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA")
    exclude("META-INF/versions/**")
    exclude("META-INF/maven/**")
    exclude("META-INF/INDEX.LIST")
    // sqlite-jdbc 自带 24 个平台的 native 库（解压后约 24MB、压缩后约 13MB）。
    // 这里只保留主流服务端平台，其余全部剔除：
    //   保留  Linux x86_64 / aarch64、Linux-Musl x86_64、Windows x86_64、macOS x86_64 / aarch64
    //   剔除  Android、FreeBSD、ppc64、riscv64、32 位 x86/arm、Windows arm
    // 若需要其它平台，去掉对应的 exclude 行即可。
    exclude("org/sqlite/native/Linux-Android/**")
    exclude("org/sqlite/native/FreeBSD/**")
    exclude("org/sqlite/native/Linux/ppc64/**")
    exclude("org/sqlite/native/Linux/riscv64/**")
    exclude("org/sqlite/native/Linux/arm/**")
    exclude("org/sqlite/native/Linux/armv6/**")
    exclude("org/sqlite/native/Linux/armv7/**")
    exclude("org/sqlite/native/Linux/x86/**")
    exclude("org/sqlite/native/Linux-Musl/x86/**")
    exclude("org/sqlite/native/Linux-Musl/aarch64/**")
    exclude("org/sqlite/native/Windows/aarch64/**")
    exclude("org/sqlite/native/Windows/armv7/**")
    exclude("org/sqlite/native/Windows/x86/**")
}
