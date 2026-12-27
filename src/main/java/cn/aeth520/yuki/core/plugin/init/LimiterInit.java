package cn.aeth520.yuki.core.plugin.init;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.core.plugin.interfaces.Init;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.message.Logs;

import org.bukkit.Bukkit;

public final class LimiterInit implements Init {
    @Override
    public void init() {
        Logs.consolePrefixed("&a✦ PacketLimiter has taken its post at the gate.");
        Bukkit.getScheduler().runTaskTimerAsynchronously(Yuki.getInstance(), () -> {
            for (PlayerSession player : PluginLoader.INSTANCE.getSessionRegistry().getEntries()) {
                player.cancelledPackets.set(0);
            }
        }, 1, 40);
    }
}
