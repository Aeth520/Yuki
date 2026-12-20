package cn.aeth520.yuki.pipeline.bukkit;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.pipeline.bukkit.abstracts.SessionEventBridge;

import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.server.PluginDisableEvent;

public final class PluginDisableWatch extends SessionEventBridge {
    @EventHandler()
    private void onDisable(PluginDisableEvent event) {
        if (event.getPlugin().getName().contains("Yuki") && !PluginLoader.INSTANCE.isDisable()) {
            if (!Bukkit.getOnlinePlayers().isEmpty()) {
                Bukkit.getOnlinePlayers().forEach(player -> player.kickPlayer(PluginLoader.INSTANCE.getTranslations().i18nWithoutPrefix("kick.maintenance")));
            }
            PluginLoader.INSTANCE.stop();
        }
    }
}
