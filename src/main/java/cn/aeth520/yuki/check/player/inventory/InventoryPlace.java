package cn.aeth520.yuki.check.player.inventory;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.InventoryCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.BlockPlace;

@CheckData(
        name = "InventoryPlace",
        type = CheckType.INVENTORY,
        description = "Open inventory while placement"
)
public final class InventoryPlace extends InventoryCheck {
    public InventoryPlace(PlayerSession player) {
        super(player);
    }

    public void onBlockPlace(BlockPlace place) {
        if (player.hasInventoryOpen) {
            if (buffer++ > 3) {
                if (shouldModifyPackets() && reportViolation()) {
                    place.resync();
                    closeInventory();
                    player.onPacketCancel();
                }
            }
        } else {
            decayBufferOrViolations();
        }
    }
}
