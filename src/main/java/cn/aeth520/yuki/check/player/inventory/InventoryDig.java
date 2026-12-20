package cn.aeth520.yuki.check.player.inventory;

import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.InventoryCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.BlockBreak;

import com.github.retrooper.packetevents.protocol.player.DiggingAction;

@CheckData(
        name = "InventoryDig",
        description = "Open inventory while dig",
        decay = 0.15,
        setback = 8
)
public final class InventoryDig extends InventoryCheck {
    public InventoryDig(PlayerSession player) {
        super(player);
    }

    @Override
    public void onBlockBreak(BlockBreak blockBreak) {
        if (blockBreak.action != DiggingAction.START_DIGGING) return;

        if (player.hasInventoryOpen) {
            if (buffer++ > 3) {
                if (reportViolation()) {
                    player.onPacketCancel();
                    blockBreak.cancel();
                }
                closeInventory();
            }
        } else {
            decayBufferOrViolations();
        }
    }
}
