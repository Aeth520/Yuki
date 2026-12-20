package cn.aeth520.yuki.util.inventory.slot;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.inventory.EquipmentType;
import cn.aeth520.yuki.util.inventory.InventoryStorage;

import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.enchantment.type.EnchantmentTypes;
import com.github.retrooper.packetevents.protocol.player.GameMode;

public final class EquipmentSlot extends Slot {
    final EquipmentType type;

    public EquipmentSlot(EquipmentType type, InventoryStorage menu, int slot) {
        super(menu, slot);
        this.type = type;
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean mayPlace(ItemStack slot) {
        return type == EquipmentType.getEquipmentSlotForItem(slot);
    }

    public boolean mayPickup(PlayerSession slot) {
        ItemStack stack = this.getItem();
        return (stack.isEmpty() || slot.gamemode == GameMode.CREATIVE || stack.getEnchantmentLevel(EnchantmentTypes.BINDING_CURSE, Yuki.getInstance().getPacketEventsManager().getServerVersion().toClientVersion()) == 0) && super.mayPickup(slot);
    }
}
