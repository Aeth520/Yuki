# 10 · 存储与违规记录

Yuki 的存储层是「**接口 → 后端注册表 → 具体实现**」三层结构，目的是让数据库实现可替换、可裁剪、可由第三方注册。

---

## 1. 分层结构

```
ViolationDatabaseManager        // 启动入口 & 类型解析
  └─ BackendRegistry            // 全局后端注册表（单例）
       ├─ OrmLiteDatabaseManager  (type = "sqlite")
       │    ├─ HikariCP 连接池
       │    ├─ ORMLite ConnectionSource
       │    └─ CompositeStorage
       │         ├─ ViolationOrmLiteUtil  (ViolationManager)
       │         └─ HistoryOrmLiteUtil    (CheckInfoManager)
       └─ MongoDBDatabaseManager  (type = "mongodb")
```

### 接口职责

| 接口 | 位置 | 职责 |
|------|------|------|
| [Backend](../../src/main/java/cn/aetheris/yuki/api/storage/Backend.java) | `api/storage` | `getType()` / `start()` / `stop()` / `getStorage()` / `isAvailable()` |
| [Storage](../../src/main/java/cn/aetheris/yuki/api/storage/Storage.java) | `api/storage` | 面向调用方的统一门面 |
| [CompositeStorage](../../src/main/java/cn/aetheris/yuki/api/storage/CompositeStorage.java) | `api/storage` | 组合 `ViolationManager` + `CheckInfoManager`，缺失时安全降级 |
| [DatabaseManager](../../src/main/java/cn/aetheris/yuki/core/database/interfaces/DatabaseManager.java) | `core/database` | 连接源管理 |
| [ViolationManager](../../src/main/java/cn/aetheris/yuki/core/database/interfaces/ViolationManager.java) | `core/database` | 按玩家聚合的违规计数 |
| [CheckInfoManager](../../src/main/java/cn/aetheris/yuki/core/database/interfaces/CheckInfoManager.java) | `core/database` | 违规日志的写入/分页/清除 |

`Storage` 门面方法：

| 方法 | 用途 |
|------|------|
| `logAlert(...)` | 写一条违规日志（12 个参数：玩家、实验性、verbose、检查名、VL、描述、ping、卡顿、TPS、品牌、版本） |
| `getViolations(player)` | 返回 `Map<检查名, VL>` |
| `getLogCount(player)` | 日志条数 |
| `getViolationLogs(player, page, limit)` | 分页查询 |
| `clearLogs(player)` / `clearAllLogs()` | 清除 |
| `close()` | 释放 |

---

## 2. 启动与类型解析

[ViolationDatabaseManager](../../src/main/java/cn/aetheris/yuki/core/database/ViolationDatabaseManager.java)：

1. 构造时读取 `database-manager.data-type`（默认 `sqlite`）。
2. `start()` 清空并注册后端：
   - `OrmLiteDatabaseManager`（始终可用）
   - `MongoDBDatabaseManager`（驱动缺失时捕获 `NoClassDefFoundError` 并打印提示）
3. `resolveType(...)` 映射：

| 配置值 | 实际后端 |
|--------|----------|
| `mongodb` | `mongodb` |
| `h2` / `sqlite` / `mysql` / `mariadb` | `sqlite`（OrmLite 统一处理） |
| 未知 | `sqlite`，并打印警告 |

4. `registry.getOrDefault(resolvedType, "sqlite")` 取后端并 `start()`。
5. 从 `Storage` 中取出 `CompositeStorage` 的两个子管理器，暴露为 `getCheckInfoManager()` / `getViolationManager()`。

> 注意：`mysql` / `mariadb` / `h2` 共用**同一个 OrmLite 后端**，区别只在 JDBC URL 与驱动。`OrmLiteDatabaseManager.getType()` 返回固定字符串 `"sqlite"`。

---

## 3. OrmLite 后端

[OrmLiteDatabaseManager](../../src/main/java/cn/aetheris/yuki/core/database/type/OrmLiteDatabaseManager.java#L50-L148) 的启动流程：

```
读取 data-type
  ├─ mariadb → mysql
  ├─ mysql  → jdbc:mysql://host:port/db（HikariCP + 时区/SSL 参数）
  ├─ sqlite → plugins/Yuki/data.sqlite
  └─ h2     → plugins/Yuki/h2/
HikariConfig
  ├─ poolName  = "Yuki-<type>-Pool"
  ├─ maximumPoolSize = 10
  ├─ minimumIdle = 2
  └─ connectionTimeout = 30000
DataSourceConnectionSource
TableUtils.createTableIfNotExists(CheckInfo)
TableUtils.createTableIfNotExists(Violation)
CompositeStorage(ViolationOrmLiteUtil, HistoryOrmLiteUtil)
```

MySQL 驱动版本低于 8.0.28 时自动使用 `useSSL=false`，否则使用 `sslMode=DISABLED`；`ssl: true` 时不附加禁用参数。

`stop()` 依次关闭 storage、connectionSource、Hikari 数据源。

---

## 4. 数据表

### `check_info`（CheckInfo）

| 列 | 类型 | 说明 |
|----|------|------|
| `id` | 自增主键 | |
| `server` | String | 服务器名（`database-manager.server-name`） |
| `uuid` | UUID | 玩家 UUID |
| `playerName` | String | 玩家名 |
| `check_name` | String | 检查名 |
| `verbose` | LONGTEXT | 详细数据 |
| `vl` | int | 触发时 VL |
| `description` | String | 检查描述 |
| `exp` | boolean | 是否实验性 |
| `created_at` | long | 毫秒时间戳 |
| `ping` | String | `transactionPing/keepAlivePing` |
| `lagging` | boolean | 服务器卡顿 |
| `move_lagging` | boolean | 移动延迟 |
| `tps` | String | 保留两位的 TPS |
| `brand` | String | 客户端品牌 |
| `version` | String | 客户端版本名 |

### `violation`（Violation）

| 列 | 类型 | 说明 |
|----|------|------|
| `id` | 自增主键 | |
| `vl` | int | 违规值 |
| `uuid` | String | 玩家 UUID |
| `check_name` | String | 检查名 |
| `ip` | String | 玩家 IP |

---

## 5. MongoDB 后端

[MongoDBDatabaseManager](../../src/main/java/cn/aetheris/yuki/core/database/type/MongoDBDatabaseManager.java) 使用 `org.mongodb:mongodb-driver-sync`，读取：

```yaml
database-manager:
  mongodb:
    host: localhost
    port: 27017
    database: your_database_name
    username: your_username
    password: your_password
    authentication-database: admin
```

DAO 为 `HistoryMongoDBUtil`（日志）。驱动只在 `-PdbDrivers=mongodb` 构建时打包，否则启动时打印：

```
MongoDB driver not bundled — rebuild with -PdbDrivers=mongodb to enable MongoDB support.
```

---

## 6. 数据库配置

`databases/<lang>.yml` → `plugins/Yuki/database.yml`：

| 键 | 默认 | 说明 |
|----|------|------|
| `database-manager.data-type` | `sqlite` | `sqlite` / `mysql` / `mariadb` / `h2` / `mongodb` |
| `database-manager.server-name` | `ServerName` | 日志中的服务器标识 |
| `database-manager.mysql.host` | `localhost` | |
| `database-manager.mysql.port` | `3306` | |
| `database-manager.mysql.database` | `your_database` | |
| `database-manager.mysql.username` / `password` | | |
| `database-manager.mysql.ssl` | `false` | |
| `database-manager.mongodb.*` | | 见上 |

---

## 7. 记录从哪里写入

| 触发点 | 写入内容 |
|--------|----------|
| 惩罚命令 `[save]` | `CheckInfoManager.logAlertSync(...)`，字段来自当前 `PlayerData` 与 `Check` |
| `/yuki history` | 读取 `getViolations` / `getViolationLogs` |
| `/yuki log` | 按 flag ID 上传日志（见 `command/sub/Log.java`） |
| 玩家退出（可选） | `function.save-violations-on-leave: true` 时保存 VL |

`CompositeStorage.logAlert` 内部就是转发到 `CheckInfoManager`，因此**只要 `[save]` 动作存在，日志才会入库**；仅有 `[alert]` 不会持久化。

---

## 8. 扩展自定义后端

第三方可通过 `BackendRegistry` 注册自己的实现：

```java
BackendRegistry.getInstance().register(new MyBackend()); // getType() 返回自定义类型名
```

但 `ViolationDatabaseManager.resolveType` 只识别内置类型，自定义后端需要替换/扩展该解析逻辑才能被选用。`BackendRegistry` 提供 `get` / `getOrDefault` / `getAvailableTypes` / `unregister` / `clear`。
