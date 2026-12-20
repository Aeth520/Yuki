package cn.aeth520.yuki.pipeline.bukkit;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.check.combat.killaura.AttackProtocolOrder;
import cn.aeth520.yuki.check.player.interaction.AirPlacement;
import cn.aeth520.yuki.check.player.interaction.PlaceSpeed;
import cn.aeth520.yuki.check.player.scaffold.ScaffoldRotation;
import cn.aeth520.yuki.pipeline.bukkit.abstracts.AbstractListener;
import cn.aeth520.yuki.player.PlayerSession;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockPlaceEvent;

public class PlayerBlockPlaceListener extends AbstractListener {

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerBlockPlaceEvent(BlockPlaceEvent event) {
        final Player player = event.getPlayer();
        final PlayerSession data = getData(player);
        if (data == null) return;
        if (event.isCancelled()) {
            Bukkit.getScheduler().runTaskAsynchronously(Yuki.getInstance(), () -> {
                data.cancelledBlockTicks = System.currentTimeMillis();
                AirPlacement placeA = data.getCheckManager().getCheck(AirPlacement.class);
                ScaffoldRotation scaffoldF = data.getCheckManager().getCheck(ScaffoldRotation.class);
                PlaceSpeed fastPlaceA = data.getCheckManager().getCheck(PlaceSpeed.class);
                AttackProtocolOrder killAuraD = data.getCheckManager().getCheck(AttackProtocolOrder.class);
                if (scaffoldF != null) scaffoldF.buffer = 0;
                if (fastPlaceA != null) fastPlaceA.buffer = 0;
                if (placeA != null) placeA.buffer = 0;
                if (event.canBuild() && event.getBlockPlaced().getType().isSolid()) {
                    if (killAuraD != null) killAuraD.lastDoStuffTime = System.currentTimeMillis();
                }
            });
        }
    }

}
