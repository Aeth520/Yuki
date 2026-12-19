package cn.aeth520.yuki.util.item;

import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.latency.CompensatedWorld;

import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;

public class AlwaysUseItem extends ItemBehaviour {
    public static final AlwaysUseItem INSTANCE = new AlwaysUseItem();

    @Override
    public boolean canUse(ItemStack item, CompensatedWorld world, PlayerData player, InteractionHand hand) {
        return true;
    }

}
