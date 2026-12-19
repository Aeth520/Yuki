package cn.aeth520.yuki;

import cn.aeth520.yuki.functionality.PacketEventsManager;
import cn.aeth520.yuki.listener.bukkit.PluginLoadListener;
import cn.aeth520.yuki.listener.bukkit.ViaVersionCompatListener;
import cn.aeth520.yuki.platform.Platform;
import cn.aeth520.yuki.platform.bukkit.BukkitPlatform;
import cn.aeth520.yuki.util.message.LogUtils;

import lombok.Getter;
import lombok.Setter;
import org.bukkit.Bukkit;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

@Getter
@Setter
public final class Yuki extends JavaPlugin {
    @Getter
    private static Yuki instance;
    @Getter
    @Setter
    private static volatile boolean enablePlugin;
    private PacketEventsManager packetEventsManager;
    private Platform platform;

    public Yuki() {
    }

    @Override
    public void onDisable() {
        // A hard Validate assertion is not used here: PacketEvents can disable the plugin during
        // init() inside onEnable() (which calls this method) while internal state is still incomplete,
        // and a thrown exception would only obscure the real root cause.
        if (packetEventsManager != null) {
            try {
                HandlerList.unregisterAll(this);
                packetEventsManager.disable();
            } catch (Throwable throwable) {
                this.getLogger().warning("Yuki 关闭时出现异常（已忽略）：" + throwable);
            }
        }
        instance = null;
    }

    @Override
    public void onLoad() {
        instance = this;
        enablePlugin = false;
        platform = new BukkitPlatform(this);

        packetEventsManager = new PacketEventsManager();
        packetEventsManager.load();

        LogUtils.consolePrefixed("&aPacketEvent Initialized!");
    }

    @Override
    public void onEnable() {
        instance = this;

        // When PacketEvents meets a server version it does not recognize (or a ViaVersion/ProtocolLib
        // version that is too old), it calls Bukkit's disablePlugin() directly from inside init().
        // Continuing on to Main.start() then makes Bukkit throw IllegalPluginAccessException, which
        // buries the real root cause (version incompatibility) under a stack trace.
        // Trap that case explicitly and emit an actionable message.
        try {
            packetEventsManager.init();
        } catch (Throwable throwable) {
            // Note: PacketEvents may already have disabled the plugin inside init(), which runs
            // onDisable and clears the static instance, so this must use this.getLogger() and not LogUtils.
            this.getLogger().severe("PacketEvents 初始化失败，Yuki 将禁用自身：" + throwable);
            throwable.printStackTrace();
            // The plugin may already be disabled by PacketEvents, so the scheduler must not be used
            // here (it throws IllegalPluginAccessException).
            if (isEnabled()) {
                Bukkit.getServer().getPluginManager().disablePlugin(this);
            }
            return;
        }

        if (!isEnabled()) {
            // PacketEvents disabled the plugin directly inside init(), so onDisable has already run.
            this.getLogger().severe("PacketEvents 已禁用 Yuki（通常是服务端版本或依赖插件版本不受支持），请检查上方 PacketEvents 的提示。");
            return;
        }

        if (!platform.checkJavaVersion()) {
            Bukkit.getScheduler().runTaskLater(this, () -> {
                Bukkit.getServer().getPluginManager().disablePlugin(this);
            }, 60L);
            return;
        }

        Main.start();
        platform.registerListener(new PluginLoadListener());
        platform.registerListener(new ViaVersionCompatListener());
    }

    public void disablePlugin() {
        setEnablePlugin(false);
        platform.disablePlugin();
    }

    public void console(String info) {
        platform.console(info);
    }

    public Thread getMainThread() {
        return platform.getMainThread();
    }
}
