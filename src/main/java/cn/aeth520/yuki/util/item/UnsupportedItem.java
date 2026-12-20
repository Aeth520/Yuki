package cn.aeth520.yuki.util.item;

import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.client.ClientWorld;

import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;

public class UnsupportedItem extends ItemBehaviour {
    public static final UnsupportedItem INSTANCE = new UnsupportedItem();

    @Override
    public boolean canUse(ItemStack item, ClientWorld world, PlayerSession player, InteractionHand hand) {
        return false;
    }

}
