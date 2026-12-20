package cn.aeth520.yuki.util.inventory.slot;

import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.inventory.InventoryStorage;

import com.github.retrooper.packetevents.protocol.item.ItemStack;

public final class ResultSlot extends Slot {
    public ResultSlot(InventoryStorage container, int slot) {
        super(container, slot);
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return false;
    }

    @Override
    public void onTake(PlayerSession player, ItemStack stack) {
    }
}
