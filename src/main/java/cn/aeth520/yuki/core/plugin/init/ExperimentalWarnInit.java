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
                Logs.consolePrefixed("&e✦ function.experimental 已亮起：凡是在 punishments.yml 惩罚组里被点名的实验性检查，都会加入判定。");
                Logs.consolePrefixed("&e✦ 请先在测试服亲手验证它们；生产环境更建议让总开关继续歇着，再用 function.experimental-checks 一项一项放行。");
                return;
            }

            Logs.consolePrefixed("&7✦ 目前有 " + countExperimentalChecks()
                    + " 项实验性检查在后台小憩（默认关闭）。想唤醒它们，得同时拿到两把钥匙：实验性开关，以及惩罚组的点名。");
            Logs.consolePrefixed("&7✦ 别在生产环境一口气全叫醒。验证单项：把检查名写进 settings.yml 的 function.experimental-checks，再执行 /yuki reload；");
            Logs.consolePrefixed("&7✦ 另外，它还必须出现在 punishments.yml 的某个惩罚组里，否则依然不会启用。");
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
