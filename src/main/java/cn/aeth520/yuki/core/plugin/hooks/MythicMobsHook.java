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
            // No 5.x-only restriction: the reflective bridge handles both 4.x and 5.x, and a failed
            // resolve leaves the hook disabled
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
