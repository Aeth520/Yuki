package cn.aeth520.yuki.core.plugin.stop;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.core.plugin.interfaces.Stop;

public final class DatabaseTerminate implements Stop {

    @Override
    public void stop() {
        PluginLoader.INSTANCE.getDatabaseManager().stop();
    }
}
