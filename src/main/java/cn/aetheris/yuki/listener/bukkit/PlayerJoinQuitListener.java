package cn.aetheris.yuki.listener.bukkit;

import cn.aetheris.yuki.Yuki;
import cn.aetheris.yuki.PluginLoader;
import cn.aetheris.yuki.api.AbstractCheck;
import cn.aetheris.yuki.listener.bukkit.abstracts.AbstractListener;
import cn.aetheris.yuki.player.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashMap;
import java.util.Map;

public final class PlayerJoinQuitListener extends AbstractListener {

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPlayerJoin(PlayerJoinEvent event) {
        final Player player = event.getPlayer();
        final PlayerData data = getData(player);

        Bukkit.getScheduler().runTaskLaterAsynchronously(Yuki.getInstance(), () -> {

            if (player.hasPermission("yuki.commands.alerts") && player.hasPermission("yuki.commands.alerts.enable-on-join")) {
                PluginLoader.INSTANCE.getAlertManager().toggleAlerts(player.getUniqueId());
            }
            if (player.hasPermission("yuki.commands.spectate")
                    && PluginLoader.INSTANCE.getConfigManager().getConfig().getBooleanElse("output.spectators.hide-all", false)) {
                PluginLoader.INSTANCE.getSpectateManager().onLogin(player);
            }

            if (PluginLoader.INSTANCE.getConfigManager().getConfig().getBooleanElse("save-violations-on-leave", false)) {
                if (data != null) {

                    Map<String, Integer> violations = PluginLoader.INSTANCE.getDatabaseManager().getViolationManager().getViolations(player);
                    if (violations == null || violations.isEmpty()) {
                        return;
                    }
                    for (AbstractCheck checks : data.getCheckManager().allChecks.values()) {
                        if (violations.containsKey(checks.getCheckName())) {
                            for (Integer vl : violations.values()) {
                                checks.setViolations(vl);
                            }
                        }
                    }
                }
            }
        }, 20L);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerQuit(PlayerQuitEvent event) {
        final Player player = event.getPlayer();

        Bukkit.getScheduler().runTaskAsynchronously(Yuki.getInstance(), () -> {
            final PlayerData data = getData(player);

            final Map<String, Double> violations = new HashMap<>();

            if (!PluginLoader.INSTANCE.getConfigManager().getConfig().getBooleanElse("save-violations-on-leave", false)) {
                return;
            }

            if (data != null) {
                for (AbstractCheck checks : data.getCheckManager().allChecks.values()) {
                    if (checks.getViolations() > 0 && checks.getCheckName() != null) {
                        violations.put(checks.getCheckName(), checks.getViolations());
                    }
                }
            }
            if (!violations.isEmpty()) {
                PluginLoader.INSTANCE.getDatabaseManager().getViolationManager().logAlertSync(player, data, violations);
            }
        });
    }
}
