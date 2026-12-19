package cn.aeth520.yuki.core.plugin.hooks;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;

import java.util.List;

/**
 * 与本插件同时处理数据包的插件清单。
 *
 * <p>这类插件会自行补偿移动、攻击或放置包，与本插件的预测结果叠加后容易出现双倍修正
 * 或互相打架。清单只用于「检测到就提示 / 相关检查让位」，不做任何拦截或卸载。</p>
 */
public final class PluginConflictRegistry {

    /** 会与本插件重复处理数据包的插件名。 */
    private static final List<String> PACKET_LISTENING_PLUGINS = List.of(
            "Matrix",
            "Vulcan",
            "LightAntiCheat",
            "EasyAntiCheat",
            "Verus",
            "GrimAC",
            "PolarLoader",
            "SpiterLoader",
            "Medusa",
            "AxiomPaper",
            "ItemAdder",
            "ThePitPremium",
            "ThePitUltimate"
    );

    private PluginConflictRegistry() {
    }

    public static List<String> packetListeningPlugins() {
        return PACKET_LISTENING_PLUGINS;
    }

    /**
     * @return 已安装且已启用的冲突插件名，没有则为空列表
     */
    public static List<String> loadedConflicts() {
        PluginManager pluginManager = Bukkit.getPluginManager();
        return PACKET_LISTENING_PLUGINS.stream()
                .filter(name -> {
                    Plugin plugin = pluginManager.getPlugin(name);
                    return plugin != null && plugin.isEnabled();
                })
                .toList();
    }

    /**
     * 是否有任意一个会重复处理数据包的插件在线。
     */
    public static boolean anyLoaded() {
        return !loadedConflicts().isEmpty();
    }
}
