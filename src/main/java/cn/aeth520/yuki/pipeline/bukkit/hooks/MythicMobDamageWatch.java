package cn.aeth520.yuki.pipeline.bukkit.hooks;

import cn.aeth520.yuki.pipeline.bukkit.abstracts.SessionEventBridge;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.hook.MythicMobsReflect;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

public final class MythicMobDamageWatch extends SessionEventBridge {
    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        final PlayerSession data = getData(player);

        if (data == null) {
            return;
        }
        if (MythicMobsReflect.isMythicMob(event.getDamager())) {
            data.setSinceMythicMobTicks(0);
        }
    }
}
