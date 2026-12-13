package cn.aeth520.yuki.core.tick.impl;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.core.tick.Tickable;
import cn.aeth520.yuki.player.PlayerData;

public final class BlockDataTick implements Tickable {

    @Override
    public void tick() {
        if (Yuki.getInstance() == null || PluginLoader.INSTANCE.isDisable()) {
            return;
        }
        for (PlayerData player : PluginLoader.INSTANCE.getPlayerDataManager().getEntries()) {
            player.blockHistory.cleanup(PluginLoader.INSTANCE.getTickManager().currentTick - 2);
        }
    }
}