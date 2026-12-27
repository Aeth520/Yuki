package cn.aeth520.yuki.core.plugin.init;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.AbstractAPI;
import cn.aeth520.yuki.core.plugin.interfaces.Init;
import cn.aeth520.yuki.util.message.Logs;

import org.bukkit.Bukkit;
import org.bukkit.plugin.ServicePriority;

public final class AntiCheatAPInit implements Init {
    @Override
    public void init() {
        Bukkit.getServicesManager().register(AbstractAPI.class, PluginLoader.INSTANCE.getExternalAPI(), Yuki.getInstance(), ServicePriority.Normal);
        Logs.consolePrefixed("&a✦ PlayerAPI has opened its ledger.");
    }
}
