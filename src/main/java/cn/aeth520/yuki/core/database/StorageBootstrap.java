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
import cn.aeth520.yuki.util.message.Logs;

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
        Logs.consolePrefixed("&a✦ Noted: &b" + dataManagerType + "&a is the database schema in use.");
        Logs.consolePrefixed("&a✦ Opening the database drawers for &b" + dataManagerType + "&a...");

        BackendRegistry registry = BackendRegistry.getInstance();
        registry.clear();
        registry.register(new SqlBackend());
        try {
            registry.register(new MongoBackend());
        } catch (NoClassDefFoundError e) {
            Logs.consolePrefixed("&7MongoDB driver not bundled — rebuild with &b-PdbDrivers=mongodb &7to enable MongoDB support.");
        }

        String resolvedType = resolveType(dataManagerType);
        backend = registry.getOrDefault(resolvedType, "sqlite");
        if (backend == null) {
            Logs.consolePrefixed("&cNo storage backend available, defaulting to SQLite.");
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

        Logs.consolePrefixed("&a✦ Database is up and keeping its memories safe.");
    }

    private String resolveType(String type) {
        return switch (type) {
            case "mongodb" -> "mongodb";
            case "h2", "sqlite", "mysql", "mariadb" -> "sqlite";
            default -> {
                Logs.consolePrefixed("&c" + type + " &cis unknown database type, default is SQLite.");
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
