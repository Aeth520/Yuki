package cn.aeth520.yuki.pipeline.bukkit;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.check.combat.killaura.AttackProtocolOrder;
import cn.aeth520.yuki.pipeline.bukkit.abstracts.AbstractListener;
import cn.aeth520.yuki.player.PlayerSession;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerItemConsumeEvent;

public class PlayerConsumeListener extends AbstractListener {
    @EventHandler
    public void playerConsume(PlayerItemConsumeEvent event) {
        final Player player = event.getPlayer();
        final PlayerSession data = getData(player);

        if (data == null) return;

        Bukkit.getScheduler().runTaskAsynchronously(Yuki.getInstance(), () -> {
            AttackProtocolOrder check = data.getCheckManager().getCheck(AttackProtocolOrder.class);
            if (check == null) {
                return;
            }

            check.lastDoStuffTime = System.currentTimeMillis();
        });
    }
}
