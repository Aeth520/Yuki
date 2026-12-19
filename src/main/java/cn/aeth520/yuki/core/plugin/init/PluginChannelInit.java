package cn.aeth520.yuki.core.plugin.init;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.core.plugin.interfaces.Init;
import cn.aeth520.yuki.listener.channel.GeyserChannelListener;

import org.bukkit.Bukkit;

public final class PluginChannelInit implements Init {
    @Override
    public void init() {
        if (PluginLoader.INSTANCE.getConfigManager().isHookGeyserBungee()) {
            Bukkit.getMessenger().registerIncomingPluginChannel(
                    Yuki.getInstance(),
                    "yuki:bedrock",
                    new GeyserChannelListener());
        }
    }
}
