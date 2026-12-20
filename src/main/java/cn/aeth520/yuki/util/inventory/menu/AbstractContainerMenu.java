package cn.aeth520.yuki.util.inventory.menu;

import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.inventory.ClickAction;
import cn.aeth520.yuki.util.inventory.Inventory;
import cn.aeth520.yuki.util.inventory.slot.ResultSlot;
import cn.aeth520.yuki.util.inventory.slot.Slot;

import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClickWindow;
import com.google.common.collect.Sets;
import lombok.Getter;
import lombok.Setter;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;

public abstract class AbstractContainerMenu {
    @Setter
    protected PlayerSession player;

    int quickcraftStatus = 0;
    int quickcraftType = -1;
    protected Set<Slot> quickcraftSlots = Sets.newHashSet();
    @Setter
    protected Inventory playerInventory;
    @Getter
    protected List<Slot> slots = new ArrayList<>();
    @Getter
    @NotNull
    protected ItemStack carriedItem;

    public AbstractContainerMenu(PlayerSession player, Inventory playerInventory) {
        this.player = player;
        this.playerInventory = playerInventory;
        this.carriedItem = ItemStack.EMPTY;
    }

    public AbstractContainerMenu() {
        this.carriedItem = ItemStack.EMPTY;
    }

    public static int calculateQuickcraftHeader(int header) {
        return header & 3;
    }

    public static int calculateQuickcraftMask(int mask, int button) {
        return mask & 3 | (button & 3) << 2;
    }

    public static int calculateQuickcraftType(int header) {
        return header >> 2 & 3;
    }

    public static boolean canItemQuickReplace(@Nullable Slot slot, ItemStack stack, boolean restrictAmount) {
        if (slot == null || !slot.hasItem()) {
            return true;
        }

        if (!ItemStack.isSameItemSameTags(stack, slot.getItem())) {
            return false;
        }

        int incoming = restrictAmount ? 0 : stack.getAmount();
        return slot.getItem().getAmount() + incoming <= stack.getMaxStackSize();
    }

    public static void getQuickCraftSlotCount(Set<Slot> slots, int type, ItemStack stack, int amount) {
        switch (type) {
            case 0 -> stack.setAmount(MathUtil.floor((float) stack.getAmount() / (float) slots.size()));
            case 1 -> stack.setAmount(1);
            case 2 -> stack.setAmount(stack.getType().getMaxAmount());
        }

        stack.grow(amount);
    }

    public Slot addSlot(Slot slot) {
        slot.slotListIndex = this.slots.size();
        this.slots.add(slot);
        return slot;
    }

    public void addFourRowPlayerInventory() {
        for (int slot = Inventory.ITEMS_START; slot < Inventory.ITEMS_END; slot++) {
            addSlot(new Slot(playerInventory.getInventoryStorage(), slot));
        }
    }

    protected void resetQuickCraft() {
        this.quickcraftStatus = 0;
        this.quickcraftSlots.clear();
    }

    public boolean isValidQuickcraftType(int type) {
        return switch (type) {
            case 0, 1 -> true;
            case 2 -> player.gamemode == GameMode.CREATIVE;
            default -> false;
        };
    }

    public ItemStack getCarried() {
        return getCarriedItem();
    }

    public void setCarried(ItemStack stack) {
        carriedItem = stack == null ? ItemStack.EMPTY : stack;
    }

    public ItemStack getPlayerInventoryItem(int slot) {
        return playerInventory.getInventoryStorage().getItem(slot);
    }

    public void setPlayerInventoryItem(int slot, ItemStack stack) {
        playerInventory.getInventoryStorage().setItem(slot, stack);
    }

    public void doClick(int button, int slotID, WrapperPlayClientClickWindow.WindowClickType clickType) {
        if (clickType == WrapperPlayClientClickWindow.WindowClickType.QUICK_CRAFT) {
            int i = this.quickcraftStatus;
            this.quickcraftStatus = calculateQuickcraftHeader(button);
            if ((i != 1 || this.quickcraftStatus != 2) && i != this.quickcraftStatus) {
                this.resetQuickCraft();
            } else if (this.getCarried().isEmpty()) {
                this.resetQuickCraft();
            } else if (this.quickcraftStatus == 0) {
                this.quickcraftType = calculateQuickcraftType(button);
                if (isValidQuickcraftType(this.quickcraftType)) {
                    this.quickcraftStatus = 1;
                    this.quickcraftSlots.clear();
                } else {
                    this.resetQuickCraft();
                }
            } else if (this.quickcraftStatus == 1) {
                if (slotID < 0) return;
                Slot slot = slots.get(slotID);
                ItemStack stack = this.getCarried();
                if (canItemQuickReplace(slot, stack, true) && slot.mayPlace(stack) && (this.quickcraftType == 2 || stack.getAmount() > this.quickcraftSlots.size()) && this.canDragTo(slot)) {
                    this.quickcraftSlots.add(slot);
                }
            } else if (this.quickcraftStatus == 2) {
                if (!this.quickcraftSlots.isEmpty()) {
                    if (this.quickcraftSlots.size() == 1) {
                        int l = (this.quickcraftSlots.iterator().next()).slotListIndex;
                        this.resetQuickCraft();
                        this.doClick(this.quickcraftType, l, WrapperPlayClientClickWindow.WindowClickType.PICKUP);
                        return;
                    }

                    ItemStack distributed = this.getCarried().copy();
                    int remaining = this.getCarried().getAmount();
                    ItemStack carried = this.getCarried();

                    for (Slot target : this.quickcraftSlots) {
                        boolean draggable = target != null
                                && canItemQuickReplace(target, carried, true)
                                && target.mayPlace(carried)
                                && (this.quickcraftType == 2 || carried.getAmount() >= this.quickcraftSlots.size())
                                && this.canDragTo(target);
                        if (!draggable) {
                            continue;
                        }

                        ItemStack portion = distributed.copy();
                        int existing = target.hasItem() ? target.getItem().getAmount() : 0;
                        getQuickCraftSlotCount(this.quickcraftSlots, this.quickcraftType, portion, existing);

                        int capacity = Math.min(portion.getMaxStackSize(), target.getMaxStackSize(portion));
                        if (portion.getAmount() > capacity) {
                            portion.setAmount(capacity);
                        }

                        remaining -= portion.getAmount() - existing;
                        target.set(portion);
                    }

                    distributed.setAmount(remaining);
                    this.setCarried(distributed);
                }

                this.resetQuickCraft();
            } else {
                this.resetQuickCraft();
            }
        } else if (this.quickcraftStatus != 0) {
            this.resetQuickCraft();
        } else if ((clickType == WrapperPlayClientClickWindow.WindowClickType.PICKUP || clickType == WrapperPlayClientClickWindow.WindowClickType.QUICK_MOVE) && (button == 0 || button == 1)) {
            ClickAction clickAction = ClickAction.values()[button];
            if (slotID == -999) {
                if (!getCarried().isEmpty()) {
                    if (clickAction == ClickAction.PRIMARY) {
                        setCarried(ItemStack.EMPTY);
                    } else {
                        getCarried().split(1);
                    }
                }
            } else if (clickType == WrapperPlayClientClickWindow.WindowClickType.QUICK_MOVE) {
                if (slotID < 0) return;

                Slot stack = getSlot(slotID);
                if (!stack.mayPickup()) {
                    return;
                }

                for (ItemStack mergedStack = this.quickMoveStack(slotID); !mergedStack.isEmpty() && ItemStack.isSameItemSameTags(stack.getItem(), mergedStack); mergedStack = this.quickMoveStack(slotID)) {
                }
            } else {
                if (slotID < 0) return;

                Slot slot = getSlot(slotID);
                ItemStack slotItem = slot.getItem();
                ItemStack carriedItem = getCarried();

                if (slot instanceof ResultSlot) {
                    player.getInventory().isPacketInventoryActive = false;
                }

                if (slotItem.isEmpty()) {
                    if (!carriedItem.isEmpty()) {
                        int insertAmount = clickAction == ClickAction.PRIMARY ? carriedItem.getAmount() : 1;
                        this.setCarried(slot.safeInsert(carriedItem, insertAmount));
                    }
                } else if (slot.mayPickup()) {
                    if (carriedItem.isEmpty()) {
                        int takeAmount = clickAction == ClickAction.PRIMARY ? slotItem.getAmount() : (slotItem.getAmount() + 1) / 2;
                        Optional<ItemStack> takenOptional = slot.tryRemove(takeAmount, Integer.MAX_VALUE, player);
                        takenOptional.ifPresent((taken) -> {
                            this.setCarried(taken);
                            slot.onTake(player, taken);
                        });
                    } else if (slot.mayPlace(carriedItem)) {
                        if (ItemStack.isSameItemSameTags(slotItem, carriedItem)) {
                            int insertAmount = clickAction == ClickAction.PRIMARY ? carriedItem.getAmount() : 1;
                            this.setCarried(slot.safeInsert(carriedItem, insertAmount));
                        } else if (carriedItem.getAmount() <= slot.getMaxStackSize(carriedItem)) {
                            slot.set(carriedItem);
                            this.setCarried(slotItem);
                        }
                    } else if (ItemStack.isSameItemSameTags(slotItem, carriedItem)) {
                        Optional<ItemStack> optional = slot.tryRemove(slotItem.getAmount(), carriedItem.getMaxStackSize() - carriedItem.getAmount(), player);
                        optional.ifPresent((taken) -> {
                            carriedItem.grow(taken.getAmount());
                            slot.onTake(player, taken);
                        });
                    }
                }

            }
        } else if (clickType == WrapperPlayClientClickWindow.WindowClickType.SWAP) {
            Slot hoveringSlot = slots.get(slotID);

            if (button != 40 && (button < 0 || button >= 9)) return;

            button = button == 40 ? Inventory.SLOT_OFFHAND : button + Inventory.HOTBAR_OFFSET;

            ItemStack hotbarKeyStack = getPlayerInventoryItem(button);
            ItemStack hoveringItem = hoveringSlot.getItem();

            if (!hotbarKeyStack.isEmpty() || !hoveringItem.isEmpty()) {
                if (hotbarKeyStack.isEmpty()) {
                    if (hoveringSlot.mayPickup(player)) {
                        setPlayerInventoryItem(button, hoveringItem);
                        hoveringSlot.set(ItemStack.EMPTY);
                        hoveringSlot.onTake(player, hoveringItem);
                    }
                } else if (hoveringItem.isEmpty()) {
                    if (hoveringSlot.mayPlace(hotbarKeyStack)) {
                        int capacity = hoveringSlot.getMaxStackSize(hotbarKeyStack);
                        if (hotbarKeyStack.getAmount() > capacity) {
                            hoveringSlot.set(hotbarKeyStack.split(capacity));
                        } else {
                            hoveringSlot.set(hotbarKeyStack);
                            setPlayerInventoryItem(button, ItemStack.EMPTY);
                        }
                    }
                } else if (hoveringSlot.mayPickup(player) && hoveringSlot.mayPlace(hotbarKeyStack)) {
                    int capacity = hoveringSlot.getMaxStackSize(hotbarKeyStack);
                    if (hotbarKeyStack.getAmount() > capacity) {
                        hoveringSlot.set(hotbarKeyStack.split(capacity));
                        hoveringSlot.onTake(player, hoveringItem);
                        playerInventory.add(hoveringItem);
                    } else {
                        hoveringSlot.set(hotbarKeyStack);
                        setPlayerInventoryItem(button, hoveringItem);
                        hoveringSlot.onTake(player, hoveringItem);
                    }
                }
            }
        } else if (clickType == WrapperPlayClientClickWindow.WindowClickType.CLONE && player.gamemode == GameMode.CREATIVE && slotID >= 0 && carriedItem.isEmpty()) {
            Slot cloneSource = getSlot(slotID);
            if (cloneSource.hasItem()) {
                ItemStack cloned = cloneSource.getItem().copy();
                cloned.setAmount(cloned.getMaxStackSize());
                this.setCarried(cloned);
            }
        } else if (clickType == WrapperPlayClientClickWindow.WindowClickType.THROW && getCarried().isEmpty() && slotID >= 0) {
            Slot thrownFrom = getSlot(slotID);
            int throwAmount = button == 0 ? 1 : thrownFrom.getItem().getAmount();
            thrownFrom.safeTake(throwAmount, Integer.MAX_VALUE, player);
        } else if (clickType == WrapperPlayClientClickWindow.WindowClickType.PICKUP_ALL && slotID >= 0) {
            Slot clickedSlot = getSlot(slotID);

            if (!getCarried().isEmpty() && (!clickedSlot.hasItem() || !clickedSlot.mayPickup(player))) {
                int startIndex = button == 0 ? 0 : this.slots.size() - 1;
                int step = button == 0 ? 1 : -1;

                for (int pass = 0; pass < 2; ++pass) {
                    for (int index = startIndex;
                         index >= 0 && index < this.slots.size() && getCarried().getAmount() < getCarried().getMaxStackSize();
                         index += step) {
                        Slot candidate = this.slots.get(index);
                        if (!candidate.hasItem()
                                || !canItemQuickReplace(candidate, getCarried(), true)
                                || !candidate.mayPickup(player)
                                || !this.canTakeItemForPickAll(getCarried(), candidate)) {
                            continue;
                        }

                        ItemStack candidateItem = candidate.getItem();
                        boolean partialStack = candidateItem.getAmount() != candidateItem.getMaxStackSize();
                        if (pass != 0 && !partialStack) {
                            continue;
                        }

                        int space = getCarried().getMaxStackSize() - getCarried().getAmount();
                        ItemStack gathered = candidate.safeTake(candidateItem.getAmount(), space, player);
                        getCarried().grow(gathered.getAmount());
                    }
                }
            }
        }
    }

    protected boolean moveItemStackTo(ItemStack toMove, int min, int max, boolean reverse) {
        boolean merged = false;
        int index = reverse ? max - 1 : min;

        if (toMove.getType().getMaxAmount() > 1) {
            while (!toMove.isEmpty() && (reverse ? index >= min : index < max)) {
                Slot slot = this.slots.get(index);
                ItemStack existing = slot.getItem();

                if (!existing.isEmpty() && ItemStack.isSameItemSameTags(toMove, existing)) {
                    int combined = existing.getAmount() + toMove.getAmount();
                    if (combined <= toMove.getMaxStackSize()) {
                        toMove.setAmount(0);
                        existing.setAmount(combined);
                        merged = true;
                    } else if (existing.getAmount() < toMove.getMaxStackSize()) {
                        toMove.shrink(toMove.getMaxStackSize() - existing.getAmount());
                        existing.setAmount(toMove.getMaxStackSize());
                        merged = true;
                    }
                }

                index += reverse ? -1 : 1;
            }
        }

        if (!toMove.isEmpty()) {
            index = reverse ? max - 1 : min;

            while (reverse ? index >= min : index < max) {
                Slot slot = this.slots.get(index);
                if (slot.getItem().isEmpty() && slot.mayPlace(toMove)) {
                    int capacity = slot.getMaxStackSize();
                    slot.set(toMove.split(Math.min(toMove.getAmount(), capacity)));
                    merged = true;
                    break;
                }

                index += reverse ? -1 : 1;
            }
        }

        return merged;
    }

    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return true;
    }

    public ItemStack quickMoveStack(int slotID) {
        return this.slots.get(slotID).getItem();
    }

    public Slot getSlot(int slotID) {
        return this.slots.get(slotID);
    }

    public boolean canDragTo(Slot slot) {
        return true;
    }

    public int getMaxStackSize() {
        return 64;
    }
}
