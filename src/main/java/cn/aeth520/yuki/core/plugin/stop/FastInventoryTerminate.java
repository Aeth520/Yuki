package cn.aeth520.yuki.core.plugin.stop;

import cn.aeth520.yuki.core.plugin.interfaces.Stop;

import fr.mrmicky.fastinv.FastInvManager;

public class FastInventoryTerminate implements Stop {
    @Override
    public void stop() {
        FastInvManager.closeAll();
    }
}
