package cn.aetheris.yuki;

import cn.aetheris.yuki.listener.bukkit.PluginLoadListener;
import cn.aetheris.yuki.listener.bukkit.ViaVersionCompatListener;
import cn.aetheris.yuki.functionality.PacketEventsManager;
import cn.aetheris.yuki.platform.Platform;
import cn.aetheris.yuki.platform.bukkit.BukkitPlatform;
import cn.aetheris.yuki.util.message.LogUtils;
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
        // 这里不能再用 Validate 硬断言：PacketEvents 可能在 onEnable() 的 init() 阶段
        // 就把插件禁用（触发本方法），此时内部状态尚未完整建立，抛异常只会掩盖真正的根因。
        if (packetEventsManager != null) {
            try {
                HandlerList.unregisterAll(this);
                packetEventsManager.disable();
            } catch (final Throwable throwable) {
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

        // PacketEvents 在遇到它不认识的服务端版本（或 ViaVersion/ProtocolLib 版本过低）时，
        // 会在 init() 内部直接调用 Bukkit 的 disablePlugin()。此时若继续往下走到 Main.start()，
        // Bukkit 会抛 IllegalPluginAccessException，把真正的根因（版本不兼容）埋在一堆堆栈里。
        // 这里显式拦下，并给出可操作的提示。
        try {
            packetEventsManager.init();
        } catch (final Throwable throwable) {
            // 注意：PacketEvents 可能已经在 init() 内部把插件禁用，从而触发过 onDisable
            // （此时静态 instance 已被清空），所以这里只能用 this.getLogger()，不能走 LogUtils。
            this.getLogger().severe("PacketEvents 初始化失败，Yuki 将禁用自身：" + throwable);
            throwable.printStackTrace();
            // 此时插件可能已被 PacketEvents 禁用，不能再走调度器（会抛 IllegalPluginAccessException）。
            if (isEnabled()) {
                Bukkit.getServer().getPluginManager().disablePlugin(this);
            }
            return;
        }

        if (!isEnabled()) {
            // PacketEvents 在 init() 内部直接禁用了本插件，onDisable 已经跑过。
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

    public void console(final String info) {
        platform.console(info);
    }

    public Thread getMainThread() {
        return platform.getMainThread();
    }
}
