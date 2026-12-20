package cn.aeth520.yuki.util.item;

import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.client.ClientWorld;

import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.enchantment.type.EnchantmentTypes;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;

public class TridentItem extends ItemBehaviour {
    public static TridentItem INSTANCE = new TridentItem();

    @Override
    public boolean canUse(ItemStack item, ClientWorld world, PlayerSession player, InteractionHand hand) {
        if (this.nextDamageWillBreak(item)) {
            return false;
        }

        return !(item.getEnchantmentLevel(EnchantmentTypes.RIPTIDE) > 0F) || player.isInWaterOrRain();
    }

    private boolean nextDamageWillBreak(ItemStack item) {
        return item.isDamageableItem() && item.getDamageValue() >= item.getMaxDamage() - 1;
    }

}
