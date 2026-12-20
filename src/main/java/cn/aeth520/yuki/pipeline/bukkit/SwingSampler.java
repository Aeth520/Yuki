package cn.aeth520.yuki.pipeline.bukkit;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.pipeline.bukkit.abstracts.SessionEventBridge;
import cn.aeth520.yuki.player.PlayerSession;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerAnimationEvent;

public final class SwingSampler extends SessionEventBridge {

    @EventHandler(priority = EventPriority.MONITOR)
    private void onClick(PlayerAnimationEvent event) {
        if (!PluginLoader.INSTANCE.getPluginSettings().getConfig().getString("function.click-listener.mode").contains("bukkit")) {
            return;
        }

        final PlayerSession data = getData(event.getPlayer());

        if (data == null) {
            return;
        }

        if (data.getExemptProcessor().isExempt(ExemptType.INTERACT, ExemptType.LAGGING, ExemptType.PLACING)) {
            data.getClickProcessor().setSwings(0);
        }

        data.getClickProcessor().setSwings(data.getClickProcessor().getSwings() + 1);
        if (data.getClickProcessor().getLastSwing() > 0L) {
            data.getClickProcessor().setDelay(time() - data.getClickProcessor().getLastSwing());
            if (!data.getClickProcessor().getSamples().isEmpty()) {
                data.getClickProcessor().getSamples().add(data.getClickProcessor().getDelay());
            }
        }
        data.getClickProcessor().setLastSwing(time());
    }

    private long time() {
        return System.currentTimeMillis();
    }
}
