package cn.aeth520.yuki.pipeline.bukkit;

import cn.aeth520.yuki.api.PlayerAPI;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.api.events.FlagEvent;
import cn.aeth520.yuki.pipeline.bukkit.abstracts.AbstractListener;
import cn.aeth520.yuki.player.PlayerSession;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerMoveEvent;

public class PlayerMovementListener extends AbstractListener {
    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        final Player player = event.getPlayer();
        final PlayerSession data = getData(player);
        if (data == null) return;

        if (!event.isCancelled()) return;

        data.setSinceBukkitCancelMovementTicks(0);
    }

    @EventHandler
    public void FlagEvent(FlagEvent event) {
        final PlayerAPI api = event.getPlayer();
        final PlayerSession data = getData(api.getUniqueId());
        if (data == null) return;

        if (data.getSinceBukkitCancelMovementTicks() < 5L) {
            if (event.isCancelled()) return;
            if (event.getCheckType() == CheckType.MOVEMENT_VALIDATION
                    || event.getCheckType() == CheckType.GROUNDSPOOF
                    || event.getCheckType() == CheckType.VELOCITY
                    || event.getCheckType() == CheckType.INVENTORY
                    || event.getCheckType() == CheckType.BLINK) {
                event.setCancelled(true);
            }
        }
    }
}
