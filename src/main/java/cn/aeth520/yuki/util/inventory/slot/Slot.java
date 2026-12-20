package cn.aeth520.yuki.util.inventory.slot;

import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.inventory.InventoryStorage;

import com.github.retrooper.packetevents.protocol.item.ItemStack;

import java.util.Optional;

public class Slot {
    public final int inventoryStorageSlot;
    public int slotListIndex;
    protected InventoryStorage container;

    public Slot(InventoryStorage container, int slot) {
        this.container = container;
        this.inventoryStorageSlot = slot;
    }

    public ItemStack getItem() {
        return container.getItem(inventoryStorageSlot);
    }

    public boolean hasItem() {
        return !this.getItem().isEmpty();
    }

    public boolean mayPlace(ItemStack stack) {
        return true;
    }

    public void set(ItemStack stack) {
        container.setItem(inventoryStorageSlot, stack);
    }

    public int getMaxStackSize() {
        return container.getMaxStackSize();
    }

    public int getMaxStackSize(ItemStack stack) {
        return Math.min(stack.getMaxStackSize(), getMaxStackSize());
    }

    public boolean mayPickup() {
        return true;
    }

    public ItemStack safeTake(int amount, int maxAmount, PlayerSession player) {
        Optional<ItemStack> optional = this.tryRemove(amount, maxAmount, player);
        optional.ifPresent((taken) -> {
            this.onTake(player, taken);
        });
        return optional.orElse(ItemStack.EMPTY);
    }

    public Optional<ItemStack> tryRemove(int amount, int maxAmount, PlayerSession player) {
        if (!this.mayPickup(player)) {
            return Optional.empty();
        } else if (!this.allowModification(player) && maxAmount < this.getItem().getAmount()) {
            return Optional.empty();
        }

        amount = Math.min(amount, maxAmount);
        ItemStack removed = this.remove(amount);
        if (removed.isEmpty()) {
            return Optional.empty();
        }

        if (this.getItem().isEmpty()) {
            this.set(ItemStack.EMPTY);
        }

        return Optional.of(removed);
    }

    public ItemStack safeInsert(ItemStack stack, int amount) {
        if (stack.isEmpty() || !this.mayPlace(stack)) {
            return stack;
        }

        ItemStack current = this.getItem();
        int insertAmount = Math.min(Math.min(amount, stack.getAmount()), this.getMaxStackSize(stack) - current.getAmount());
        if (current.isEmpty()) {
            this.set(stack.split(insertAmount));
        } else if (ItemStack.isSameItemSameTags(current, stack)) {
            stack.shrink(insertAmount);
            current.grow(insertAmount);
            this.set(current);
        }

        return stack;
    }

    public ItemStack remove(int amount) {
        return this.container.removeItem(this.inventoryStorageSlot, amount);
    }

    public void onTake(PlayerSession player, ItemStack stack) {
    }

    public boolean allowModification(PlayerSession player) {
        return this.mayPickup(player) && this.mayPlace(this.getItem());
    }

    public boolean mayPickup(PlayerSession player) {
        return true;
    }
}
