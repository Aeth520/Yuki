package cn.aeth520.yuki.util.inventory;

import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.inventory.menu.AbstractContainerMenu;
import cn.aeth520.yuki.util.inventory.slot.EquipmentSlot;
import cn.aeth520.yuki.util.inventory.slot.ResultSlot;
import cn.aeth520.yuki.util.inventory.slot.Slot;
import cn.aeth520.yuki.util.lists.CorrectingPlayerInventoryStorage;

import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.type.ItemType;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import lombok.Getter;

public final class Inventory extends AbstractContainerMenu {
    public static final int SLOT_OFFHAND = 45;
    public static final int HOTBAR_OFFSET = 36;
    public static final int ITEMS_START = 9;
    public static final int ITEMS_END = 45;
    public static final int SLOT_HELMET = 4;
    public static final int SLOT_CHESTPLATE = 5;
    public static final int SLOT_LEGGINGS = 6;
    public static final int SLOT_BOOTS = 7;
    private static final int TOTAL_SIZE = 46;
    public int selected = 0;
    @Getter
    private CorrectingPlayerInventoryStorage inventoryStorage;

    public Inventory(PlayerSession player, CorrectingPlayerInventoryStorage inventoryStorage) {
        this.inventoryStorage = inventoryStorage;

        super.setPlayer(player);
        super.setPlayerInventory(this);

        addSlot(new ResultSlot(inventoryStorage, 0));

        for (int i = 0; i < 4; i++) {
            addSlot(new Slot(inventoryStorage, i));
        }
        for (int i = 0; i < 4; i++) {
            addSlot(new EquipmentSlot(EquipmentType.byArmorID(i), inventoryStorage, i + 4));
        }

        for (int i = 0; i < 9 * 4; i++) {
            addSlot(new Slot(inventoryStorage, i + 9));
        }

        addSlot(new Slot(inventoryStorage, 45));
    }

    public boolean hasAnyOfItemType(ItemType... items) {
        for (int i = 0; i < inventoryStorage.items.length; ++i) {
            for (ItemType item : items) {
                ItemType itemType = inventoryStorage.getItem(i).getType();
                if (itemType == item) {
                    return true;
                }
            }
        }
        return false;
    }

    public ItemStack getHelmet() {
        return inventoryStorage.getItem(SLOT_HELMET);
    }

    public ItemStack getChestplate() {
        return inventoryStorage.getItem(SLOT_CHESTPLATE);
    }

    public ItemStack getLeggings() {
        return inventoryStorage.getItem(SLOT_LEGGINGS);
    }

    public ItemStack getBoots() {
        return inventoryStorage.getItem(SLOT_BOOTS);
    }

    public ItemStack getOffhand() {
        return inventoryStorage.getItem(SLOT_OFFHAND);
    }

    public boolean hasItemType(ItemType item) {
        for (int i = 0; i < inventoryStorage.items.length; ++i) {
            if (inventoryStorage.getItem(i).getType() == item) {
                return true;
            }
        }
        return false;
    }

    public ItemStack getHeldItem() {
        return inventoryStorage.getItem(selected + HOTBAR_OFFSET);
    }

    public void setHeldItem(ItemStack item) {
        inventoryStorage.setItem(selected + HOTBAR_OFFSET, item);
    }

    public ItemStack getOffhandItem() {
        return inventoryStorage.getItem(SLOT_OFFHAND);
    }

    public boolean add(ItemStack stack) {
        return this.add(-1, stack);
    }

    public int getFreeSlot() {
        for (int slot = 0; slot < inventoryStorage.items.length; ++slot) {
            if (inventoryStorage.getItem(slot).isEmpty()) {
                return slot;
            }
        }

        return -1;
    }

    public int getSlotWithRemainingSpace(ItemStack toAdd) {
        if (this.hasRemainingSpaceForItem(getHeldItem(), toAdd)) {
            return this.selected;
        } else if (this.hasRemainingSpaceForItem(getOffhandItem(), toAdd)) {
            return 40;
        } else {
            for (int slot = ITEMS_START; slot <= ITEMS_END; ++slot) {
                if (this.hasRemainingSpaceForItem(inventoryStorage.getItem(slot), toAdd)) {
                    return slot;
                }
            }

            return -1;
        }
    }

    private boolean hasRemainingSpaceForItem(ItemStack one, ItemStack two) {
        return !one.isEmpty() && ItemStack.isSameItemSameTags(one, two) && one.getAmount() < one.getMaxStackSize() && one.getAmount() < this.getMaxStackSize();
    }

    private int addResource(ItemStack resource) {
        int slot = this.getSlotWithRemainingSpace(resource);
        if (slot == -1) {
            slot = this.getFreeSlot();
        }

        return slot == -1 ? resource.getAmount() : this.addResource(slot, resource);
    }

    private int addResource(int slot, ItemStack stack) {
        int remaining = stack.getAmount();
        ItemStack target = inventoryStorage.getItem(slot);

        if (target.isEmpty()) {
            target = stack.copy();
            target.setAmount(0);
            inventoryStorage.setItem(slot, target);
        }

        int room = Math.min(remaining, target.getMaxStackSize() - target.getAmount());
        room = Math.min(room, this.getMaxStackSize() - target.getAmount());
        if (room == 0) {
            return remaining;
        }

        target.grow(room);
        return remaining - room;
    }

    public boolean add(int slotIndex, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        } else {
            if (stack.isDamaged()) {
                if (slotIndex == -1) {
                    slotIndex = this.getFreeSlot();
                }

                if (slotIndex >= 0) {
                    inventoryStorage.setItem(slotIndex, stack.copy());
                    stack.setAmount(0);
                    return true;
                } else if (player.gamemode == GameMode.CREATIVE) {
                    stack.setAmount(0);
                    return true;
                } else {
                    return false;
                }
            } else {
                int i;
                do {
                    i = stack.getAmount();
                    if (slotIndex == -1) {
                        stack.setAmount(this.addResource(stack));
                    } else {
                        stack.setAmount(this.addResource(slotIndex, stack));
                    }
                } while (!stack.isEmpty() && stack.getAmount() < i);

                if (stack.getAmount() == i && player.gamemode == GameMode.CREATIVE) {
                    stack.setAmount(0);
                    return true;
                } else {
                    return stack.getAmount() < i;
                }
            }
        }
    }

    @Override
    public ItemStack quickMoveStack(int slotID) {
        ItemStack original = ItemStack.EMPTY;
        Slot slot = getSlots().get(slotID);

        if (slot != null && slot.hasItem()) {
            ItemStack toMove = slot.getItem();
            original = toMove.copy();
            EquipmentType equipmentslot = EquipmentType.getEquipmentSlotForItem(original);
            if (slotID == 0) {
                if (!this.moveItemStackTo(toMove, 9, 45, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (slotID >= 1 && slotID < 5) {
                if (!this.moveItemStackTo(toMove, 9, 45, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (slotID >= 5 && slotID < 9) {
                if (!this.moveItemStackTo(toMove, 9, 45, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (equipmentslot.isArmor() && !getSlots().get(8 - equipmentslot.getIndex()).hasItem()) {
                int i = 8 - equipmentslot.getIndex();
                if (!this.moveItemStackTo(toMove, i, i + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (equipmentslot == EquipmentType.OFFHAND && !getSlots().get(45).hasItem()) {
                if (!this.moveItemStackTo(toMove, 45, 46, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (slotID >= 9 && slotID < 36) {
                if (!this.moveItemStackTo(toMove, 36, 45, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (slotID >= 36 && slotID < 45) {
                if (!this.moveItemStackTo(toMove, 9, 36, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(toMove, 9, 45, false)) {
                return ItemStack.EMPTY;
            }

            if (toMove.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            }

            if (toMove.getAmount() == original.getAmount()) {
                return ItemStack.EMPTY;
            }
        }

        return original;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.inventoryStorageSlot != 0;
    }
}
