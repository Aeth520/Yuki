package cn.aeth520.yuki.pipeline.bukkit;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerLoginEvent;

public final class PluginLoadListener implements Listener {

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerLogin(PlayerLoginEvent event) {
        if (!Yuki.isEnablePlugin()) {
            event.disallow(PlayerLoginEvent.Result.KICK_OTHER, PluginLoader.INSTANCE.getLangManager().i18nWithoutPrefix("kick.loading"));
        }
    }
}
