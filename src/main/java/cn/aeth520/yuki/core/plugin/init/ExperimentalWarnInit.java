package cn.aeth520.yuki.core.plugin.init;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.core.plugin.interfaces.Init;
import cn.aeth520.yuki.runtime.CheckRegistry;
import cn.aeth520.yuki.util.message.Logs;

import org.bukkit.Bukkit;

public class ExperimentalWarnInit implements Init {
    @Override
    public void init() {
        boolean experimentalEnabled = PluginLoader.INSTANCE.getPluginSettings().isExperimentalChecks();
        Bukkit.getScheduler().runTaskLaterAsynchronously(Yuki.getInstance(), () -> {
            if (experimentalEnabled) {
                Logs.consolePrefixed("&e已开启 function.experimental：所有被 punishments.yml 惩罚组引用的实验性检查都会参与判定。");
                Logs.consolePrefixed("&e请确认已在测试服完成实测；生产环境更推荐保持默认关闭，再用 function.experimental-checks 逐项放行。");
                return;
            }

            Logs.consolePrefixed("&7当前有 " + countExperimentalChecks()
                    + " 项实验性检查默认关闭。它们需要同时通过实验性开关和惩罚组引用两道门才会启用。");
            Logs.consolePrefixed("&7不要在生产环境一次性全开。验证单项：把检查名写进 settings.yml 的 function.experimental-checks 并 /yuki reload；");
            Logs.consolePrefixed("&7该检查还必须在 punishments.yml 的某个惩罚组里，否则仍然不会启用。");
        }, 20L);
    }

    private static long countExperimentalChecks() {
        return CheckRegistry.declaredTypes().stream()
                .distinct()
                .map(type -> type.getAnnotation(CheckData.class))
                .filter(data -> data != null && data.experimental() && !data.utilityClass())
                .count();
    }
}
