package cn.aetheris.yuki.platform.bukkit;

import cn.aetheris.yuki.Yuki;
import cn.aetheris.yuki.PluginLoader;
import cn.aetheris.yuki.platform.Platform;
import cn.aetheris.yuki.util.message.ColorUtils;
import cn.aetheris.yuki.util.message.LogUtils;
import org.bukkit.Bukkit;
import org.bukkit.event.Listener;

/**
 * Bukkit implementation of {@link Platform}.
 */
public final class BukkitPlatform implements Platform {

    private final Yuki plugin;
    private final Thread mainThread;

    public BukkitPlatform(Yuki plugin) {
        this.plugin = plugin;
        this.mainThread = Thread.currentThread();
    }

    @Override
    public Yuki getPlugin() {
        return plugin;
    }

    @Override
    public void console(String message) {
        Bukkit.getConsoleSender().sendMessage(ColorUtils.color(message));
    }

    @Override
    public void disablePlugin() {
        if (!Bukkit.getOnlinePlayers().isEmpty()) {
            Bukkit.getOnlinePlayers().forEach(player ->
                    player.kickPlayer(PluginLoader.INSTANCE.getLangManager().i18nWithoutPrefix("kick.maintenance")));
        }
        Bukkit.getServer().getPluginManager().disablePlugin(plugin);
    }

    @Override
    public void registerListener(Listener listener) {
        Bukkit.getPluginManager().registerEvents(listener, plugin);
    }

    @Override
    public boolean checkJavaVersion() {
        String javaVersion = System.getProperty("java.version");
        int majorVersion;
        if (javaVersion.startsWith("1.")) {
            majorVersion = Integer.parseInt(javaVersion.split("\\.")[1]);
        } else {
            majorVersion = Integer.parseInt(javaVersion.split("\\.")[0]);
        }

        // 与 build.gradle.kts 的编译目标（Java 17）保持一致：
        // 1.8 - 1.16 时代的服务端常跑 Java 8/11/16，1.17+ 服务端常跑 Java 17/21。
        // 只要运行环境 >= 17 即可加载本插件（class 文件版本 61）。
        if (majorVersion < 17) {
            LogUtils.consolePrefixed("&cYou are using Java &e" + javaVersion + "&c. Yuki requires Java 17 or higher.");
            LogUtils.consolePrefixed("&cThe plugin will disable in 3 seconds!");
            return false;
        }
        return true;
    }

    @Override
    public Thread getMainThread() {
        return mainThread;
    }
}
