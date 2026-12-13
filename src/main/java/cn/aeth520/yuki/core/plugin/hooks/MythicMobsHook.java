package cn.aeth520.yuki.core.plugin.hooks;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.functionality.AbstractHook;
import cn.aeth520.yuki.util.hook.MythicMobsReflect;
import cn.aeth520.yuki.util.message.LogUtils;
import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

public final class MythicMobsHook extends AbstractHook {
    @Override
    public void hook() {
        final Plugin mythicMobs = Bukkit.getPluginManager().getPlugin("MythicMobs");
        if (PluginLoader.INSTANCE.getConfigManager().isHookMythicMobs() && mythicMobs != null) {
            // 不再限制必须 5.x：反射桥接同时兼容 4.x/5.x，解析失败则视为未启用
            if (!MythicMobsReflect.resolve()) {
                LogUtils.consolePrefixed("&cMythicMobs的版本不受支持! (" + mythicMobs.getDescription().getVersion() + ")!");
                return;
            }
            enabled = true;
        }
    }

    @Override
    public void unhook() {
        enabled = false;
    }

    public boolean mythicMobItem(ItemStack item) {
        if (enabled) {
            return MythicMobsReflect.isMythicItem(item);
        }
        return false;
    }
}
