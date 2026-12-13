package cn.aeth520.yuki.core.plugin.init;

import org.bukkit.Bukkit;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.core.plugin.interfaces.Init;

public class SyncInit implements Init {
    @Override
    public void init() {
        if (Yuki.getInstance() == null || PluginLoader.INSTANCE.isDisable()) {
            return;
        }

        Bukkit.getScheduler().runTaskTimerAsynchronously(Yuki.getInstance(),
                () -> PluginLoader.INSTANCE.getTickManager().tickSync(), 0, 1);
        Bukkit.getScheduler().runTaskTimerAsynchronously(Yuki.getInstance(),
                () -> PluginLoader.INSTANCE.getTickManager().tickAsync(), 0, 1);
    }
}

