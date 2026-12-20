package cn.aeth520.yuki.core.plugin.init;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.core.plugin.interfaces.Init;

import com.j256.ormlite.logger.Level;

public final class DatabaseInit implements Init {
    @Override
    public void init() {
        com.j256.ormlite.logger.Logger.setGlobalLogLevel(Level.OFF);
        PluginLoader.INSTANCE.getStorageBootstrap().start();
    }
}
