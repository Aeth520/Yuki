package cn.aeth520.yuki.core.plugin.stop;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.core.plugin.interfaces.Stop;
import org.bukkit.Bukkit;

public final class PluginChannelTerminate implements Stop {

    @Override
    public void stop() {
        Bukkit.getServer().getMessenger().unregisterIncomingPluginChannel(Yuki.getInstance());
    }
}
