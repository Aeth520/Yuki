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

        if (data.getExemptions().isExempt(ExemptType.INTERACT, ExemptType.LAGGING, ExemptType.PLACING)) {
            data.getClickTracker().setSwings(0);
        }

        data.getClickTracker().setSwings(data.getClickTracker().getSwings() + 1);
        if (data.getClickTracker().getLastSwing() > 0L) {
            data.getClickTracker().setDelay(time() - data.getClickTracker().getLastSwing());
            if (!data.getClickTracker().getSamples().isEmpty()) {
                data.getClickTracker().getSamples().add(data.getClickTracker().getDelay());
            }
        }
        data.getClickTracker().setLastSwing(time());
    }

    private long time() {
        return System.currentTimeMillis();
    }
}
