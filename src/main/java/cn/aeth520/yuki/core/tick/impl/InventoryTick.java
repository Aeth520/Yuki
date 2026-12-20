package cn.aeth520.yuki.core.tick.impl;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.core.tick.Tickable;
import cn.aeth520.yuki.player.PlayerSession;

import org.bukkit.Bukkit;

public final class InventoryTick implements Tickable {
    @Override
    public void tick() {
        if (Yuki.getInstance() == null || PluginLoader.INSTANCE.isDisable()) {
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(Yuki.getInstance(), () -> {
            for (PlayerSession player : PluginLoader.INSTANCE.getSessionRegistry().getEntries()) {
                player.getInventory().inventory.getInventoryStorage().tickWithBukkit();
            }
        });
    }
}
