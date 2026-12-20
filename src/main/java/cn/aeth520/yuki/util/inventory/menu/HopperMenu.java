package cn.aeth520.yuki.util.inventory.menu;

import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.inventory.Inventory;
import cn.aeth520.yuki.util.inventory.InventoryStorage;
import cn.aeth520.yuki.util.inventory.slot.Slot;

import com.github.retrooper.packetevents.protocol.item.ItemStack;

public final class HopperMenu extends AbstractContainerMenu {
    public HopperMenu(PlayerSession player, Inventory playerInventory) {
        super(player, playerInventory);

        InventoryStorage containerStorage = new InventoryStorage(5);
        for (int i = 0; i < 5; i++) {
            addSlot(new Slot(containerStorage, i));
        }

        addFourRowPlayerInventory();
    }

    @Override
    public ItemStack quickMoveStack(int slotID) {
        Slot slot = this.slots.get(slotID);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack moved = slot.getItem();
        ItemStack original = moved.copy();

        boolean success = slotID < 5
                ? this.moveItemStackTo(moved, 5, this.slots.size(), true)
                : this.moveItemStackTo(moved, 0, 5, false);
        if (!success) {
            return ItemStack.EMPTY;
        }

        if (moved.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        }

        return original;
    }

}
