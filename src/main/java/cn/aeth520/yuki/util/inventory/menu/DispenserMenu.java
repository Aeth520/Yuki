package cn.aeth520.yuki.util.inventory.menu;

import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.inventory.Inventory;
import cn.aeth520.yuki.util.inventory.InventoryStorage;
import cn.aeth520.yuki.util.inventory.slot.Slot;

import com.github.retrooper.packetevents.protocol.item.ItemStack;

public final class DispenserMenu extends AbstractContainerMenu {
    public DispenserMenu(PlayerSession player, Inventory playerInventory) {
        super(player, playerInventory);

        InventoryStorage containerStorage = new InventoryStorage(9);

        for (int i = 0; i < 9; i++) {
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

        boolean success = slotID < 9
                ? this.moveItemStackTo(moved, 9, 45, true)
                : this.moveItemStackTo(moved, 0, 9, false);
        if (!success) {
            return ItemStack.EMPTY;
        }

        if (moved.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        }

        if (moved.getAmount() == original.getAmount()) {
            return ItemStack.EMPTY;
        }

        slot.onTake(player, moved);
        return original;
    }
}
