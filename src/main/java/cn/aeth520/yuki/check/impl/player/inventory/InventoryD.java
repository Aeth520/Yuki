package cn.aeth520.yuki.check.impl.player.inventory;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.InventoryCheck;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.update.BlockPlace;

@CheckData(name = "InventoryD",
        type = CheckType.INVENTORY,
        description = "Open inventory while placement")
public final class InventoryD extends InventoryCheck {

    public InventoryD(PlayerData player) {
        super(player);
    }

    public void onBlockPlace(final BlockPlace place) {
        if (player.hasInventoryOpen) {

            if (buffer++ > 3) {
                if (shouldModifyPackets() && flagAndAlert()) {
                    place.resync();
                    closeInventory();
                    player.onPacketCancel();
                }
            }
        } else {
            rewardBufferAndVL();
        }
    }
}
