package cn.aeth520.yuki.platform.bukkit;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.platform.Platform;
import cn.aeth520.yuki.util.message.ColorUtils;
import cn.aeth520.yuki.util.message.LogUtils;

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
                    player.kickPlayer(PluginLoader.INSTANCE.getTranslations().i18nWithoutPrefix("kick.maintenance")));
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

        // Kept in step with the Java 17 compile target in build.gradle.kts: 1.8 - 1.16 era
        // servers usually run Java 8/11/16 while 1.17+ servers run Java 17/21, so a runtime of
        // 17 or newer is exactly what is needed to load this plugin (class file version 61).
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
