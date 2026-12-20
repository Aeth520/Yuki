package cn.aeth520.yuki.core.database;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.api.storage.Backend;
import cn.aeth520.yuki.api.storage.BackendRegistry;
import cn.aeth520.yuki.api.storage.CompositeStorage;
import cn.aeth520.yuki.api.storage.Storage;
import cn.aeth520.yuki.core.database.interfaces.AlertLogStore;
import cn.aeth520.yuki.core.database.interfaces.DatabaseLifecycle;
import cn.aeth520.yuki.core.database.interfaces.ViolationTotals;
import cn.aeth520.yuki.core.database.type.MongoBackend;
import cn.aeth520.yuki.core.database.type.SqlBackend;
import cn.aeth520.yuki.util.message.LogUtils;

import lombok.Getter;

public final class StorageBootstrap {
    private final String dataManagerType;
    @Getter
    private DatabaseLifecycle storageBootstrap;
    @Getter
    private AlertLogStore alertLogStore;
    @Getter
    private ViolationTotals violationTotals;
    @Getter
    private Storage storage;
    private Backend backend;

    public StorageBootstrap() {
        this.dataManagerType = PluginLoader.INSTANCE.getPluginSettings().getConfig()
                .getStringElse("database-manager.data-type", "sqlite")
                .toLowerCase();
    }

    public void start() {
        LogUtils.consolePrefixed("&aDetects that &b" + dataManagerType + "&a is being used as the database schema.");
        LogUtils.consolePrefixed("&aInitialising &b" + dataManagerType + "&a in database...");

        BackendRegistry registry = BackendRegistry.getInstance();
        registry.clear();
        registry.register(new SqlBackend());
        try {
            registry.register(new MongoBackend());
        } catch (NoClassDefFoundError e) {
            LogUtils.consolePrefixed("&7MongoDB driver not bundled — rebuild with &b-PdbDrivers=mongodb &7to enable MongoDB support.");
        }

        String resolvedType = resolveType(dataManagerType);
        backend = registry.getOrDefault(resolvedType, "sqlite");
        if (backend == null) {
            LogUtils.consolePrefixed("&cNo storage backend available, defaulting to SQLite.");
            backend = registry.get("sqlite");
        }

        if (backend != null) {
            backend.start();
            this.storageBootstrap = (DatabaseLifecycle) backend;
            this.storage = backend.getStorage();
            if (storage instanceof CompositeStorage composite) {
                this.alertLogStore = composite.getAlertLogStore();
                this.violationTotals = composite.getViolationTotals();
            }
        }

        LogUtils.consolePrefixed("&aDatabase Initialized!");
    }

    private String resolveType(String type) {
        return switch (type) {
            case "mongodb" -> "mongodb";
            case "h2", "sqlite", "mysql", "mariadb" -> "sqlite";
            default -> {
                LogUtils.consolePrefixed("&c" + type + " &cis unknown database type, default is SQLite.");
                yield "sqlite";
            }
        };
    }

    public void stop() {
        if (backend != null) {
            backend.stop();
        }
    }
}
