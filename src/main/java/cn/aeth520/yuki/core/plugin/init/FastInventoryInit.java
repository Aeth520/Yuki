package cn.aeth520.yuki.core.plugin.init;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.core.plugin.interfaces.Init;

import fr.mrmicky.fastinv.FastInvManager;

public class FastInventoryInit implements Init {
    @Override
    public void init() {
        FastInvManager.register(Yuki.getInstance());
    }
}
