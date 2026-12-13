package cn.aeth520.yuki.listener.bukkit.hooks;

import cn.aeth520.yuki.listener.bukkit.abstracts.AbstractListener;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.hook.MythicMobsReflect;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

public final class MythicMobListener extends AbstractListener {

    @EventHandler
    public void onDamage(final EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        final PlayerData data = getData(player);

        if (data == null) {
            return;
        }
        if (MythicMobsReflect.isMythicMob(event.getDamager())) {
            data.setSinceMythicMobTicks(0);
        }
    }
}
