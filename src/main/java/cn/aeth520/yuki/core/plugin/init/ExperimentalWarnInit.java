package cn.aeth520.yuki.core.plugin.init;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.core.plugin.interfaces.Init;
import cn.aeth520.yuki.util.message.LogUtils;

import org.bukkit.Bukkit;

public class ExperimentalWarnInit implements Init {
    @Override
    public void init() {
        if (!PluginLoader.INSTANCE.getPluginSettings().getConfig().getBoolean("function.experimental")) {
            Bukkit.getScheduler().runTaskLaterAsynchronously(Yuki.getInstance(), () -> {
                LogUtils.consolePrefixed("&c检测到您没有开启实验性模式，这可能会少很多有用的检测");
                LogUtils.consolePrefixed("&c这些检测因为还需要长久的测试来保证其的稳定性，所以您不开启就可能会造成一些绕过!");
                LogUtils.consolePrefixed("&c方法 -> settings.yml 内搜索experimental保证其为true即可!");
            }, 20L);
        }
    }
}
