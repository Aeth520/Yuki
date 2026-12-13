package cn.aeth520.yuki.listener.bukkit;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.listener.bukkit.abstracts.AbstractListener;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.server.PluginDisableEvent;

public final class PluginDisableListener extends AbstractListener {

    @EventHandler()
    private void onDisable(PluginDisableEvent event) {
        if (event.getPlugin().getName().contains("Yuki") && !PluginLoader.INSTANCE.isDisable()) {
            if (!Bukkit.getOnlinePlayers().isEmpty()) {
                Bukkit.getOnlinePlayers().forEach(player -> player.kickPlayer(PluginLoader.INSTANCE.getLangManager().i18nWithoutPrefix("kick.maintenance")));
            }
            PluginLoader.INSTANCE.stop();
        }
    }
}
