package cn.aeth520.yuki.core.tick.impl;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.core.tick.Tickable;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.netty.channel.ChannelHelper;
import org.bukkit.Bukkit;

public final class DataTick implements Tickable {
    @Override
    public void tick() {
        if (Yuki.getInstance() == null || PluginLoader.INSTANCE.isDisable()) {
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(Yuki.getInstance(), () -> {
            for (PlayerSession player : PluginLoader.INSTANCE.getSessionRegistry().getEntries()) {
                if (!ChannelHelper.isOpen(player.user.getChannel())) {
                    Bukkit.getScheduler().runTaskLaterAsynchronously(Yuki.getInstance(), () ->
                            PluginLoader.INSTANCE.getSessionRegistry().onDisconnect(player.user), 8L);
                    continue;
                }
                player.pollData();
            }
        });
    }
}
