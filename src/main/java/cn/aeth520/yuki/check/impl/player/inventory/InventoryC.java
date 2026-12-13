package cn.aeth520.yuki.check.impl.player.inventory;

import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.InventoryCheck;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.update.BlockBreak;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;

@CheckData(name = "InventoryC", description = "Open inventory while dig", setback = 8, decay = 0.15)
public final class InventoryC extends InventoryCheck {

    public InventoryC(PlayerData player) {
        super(player);
    }

    @Override
    public void onBlockBreak(BlockBreak blockBreak) {
        if (blockBreak.action != DiggingAction.START_DIGGING) return;

        if (player.hasInventoryOpen) {
            if (buffer++ > 3) {
                if (flagAndAlert()) {
                    player.onPacketCancel();
                    blockBreak.cancel();
                }
                closeInventory();
            }
        } else {
            rewardBufferAndVL();
        }
    }
}