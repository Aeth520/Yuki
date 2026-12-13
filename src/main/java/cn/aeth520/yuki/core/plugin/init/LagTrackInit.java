package cn.aeth520.yuki.core.plugin.init;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.core.plugin.interfaces.Init;

public class LagTrackInit implements Init {

    @Override
    public void init() {
        PluginLoader.INSTANCE.getLagManager().start();
    }
}
