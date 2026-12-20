package cn.aeth520.yuki.api.storage;

import cn.aeth520.yuki.core.database.entity.CheckInfo;
import cn.aeth520.yuki.core.database.interfaces.AlertLogStore;
import cn.aeth520.yuki.core.database.interfaces.ViolationTotals;

import org.bukkit.OfflinePlayer;

import java.util.List;
import java.util.Map;

public final class CompositeStorage implements Storage {
    private final ViolationTotals violationTotals;
    private final AlertLogStore alertLogStore;

    public CompositeStorage(ViolationTotals violationTotals, AlertLogStore alertLogStore) {
        this.violationTotals = violationTotals;
        this.alertLogStore = alertLogStore;
    }

    public CompositeStorage(AlertLogStore alertLogStore) {
        this.violationTotals = null;
        this.alertLogStore = alertLogStore;
    }

    public ViolationTotals getViolationTotals() {
        return violationTotals;
    }

    public AlertLogStore getAlertLogStore() {
        return alertLogStore;
    }

    @Override
    public void logAlert(OfflinePlayer offlinePlayer, boolean exp, String verbose,
                         String checkName, int violations, String description, String ping,
                         boolean lagging, boolean moveLagging, String tps, String brand, String version) {
        if (alertLogStore != null) {
            alertLogStore.logAlertSync(offlinePlayer, exp, verbose, checkName, violations,
                    description, ping, lagging, moveLagging, tps, brand, version);
        }
    }

    @Override
    public Map<String, Integer> getViolations(OfflinePlayer player) {
        if (violationTotals != null) {
            return violationTotals.getViolations(player);
        }
        return Map.of();
    }

    @Override
    public long getLogCount(OfflinePlayer player) {
        if (alertLogStore != null) {
            return alertLogStore.getLogCount(player);
        }
        return 0;
    }

    @Override
    public List<CheckInfo> getViolationLogs(OfflinePlayer player, int page, int limit) {
        if (alertLogStore != null) {
            return alertLogStore.getViolations(player, page, limit);
        }
        return List.of();
    }

    @Override
    public void clearLogs(OfflinePlayer player) {
        if (alertLogStore != null) {
            alertLogStore.clearLogs(player);
        }
    }

    @Override
    public void clearAllLogs() {
        if (alertLogStore != null) {
            alertLogStore.clearAllLogs();
        }
    }

    @Override
    public void close() {
    }
}
