package cn.aeth520.yuki.util.inventory.menu;

import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.inventory.Inventory;
import cn.aeth520.yuki.util.inventory.InventoryStorage;
import cn.aeth520.yuki.util.inventory.slot.Slot;

import com.github.retrooper.packetevents.protocol.item.ItemStack;

public final class BasicInventoryMenu extends AbstractContainerMenu {
    int rows;

    public BasicInventoryMenu(PlayerSession player, Inventory playerInventory, int rows) {
        super(player, playerInventory);
        this.rows = rows;

        InventoryStorage containerStorage = new InventoryStorage(rows * 9);

        for (int i = 0; i < rows * 9; i++) {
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
        int containerSlots = this.rows * 9;

        boolean success = slotID < containerSlots
                ? this.moveItemStackTo(moved, containerSlots, this.slots.size(), true)
                : this.moveItemStackTo(moved, 0, containerSlots, false);
        if (!success) {
            return ItemStack.EMPTY;
        }

        if (moved.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        }

        return original;
    }
}
