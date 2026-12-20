package cn.aeth520.yuki.check.player.crash;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.type.ItemType;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPluginMessage;

import java.util.HashSet;
import java.util.Set;

/**
 * Invalid Payload Book.
 */
@CheckData(
        name = "CrashBook",
        type = CheckType.CRASH,
        configName = "CrashBook",
        description = "Invalid Payload Book"
)
public final class CrashBook extends Check implements PacketCheck {
    private static final Set<ItemType> book = new HashSet<>();

    static {
        book.add(ItemTypes.WRITTEN_BOOK);
        book.add(ItemTypes.ENCHANTED_BOOK);
        book.add(ItemTypes.BOOK);
    }

    public CrashBook(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.PLUGIN_MESSAGE) {
            WrapperPlayClientPluginMessage payload = new WrapperPlayClientPluginMessage(event);
            String channel = payload.getChannelName();
            if (channel.equals("MC|BOpen") || channel.equals("MC|BEdit") || channel.equals("MC|BSign")) {
                ItemStack mian = player.getInventory().getItemInHand(InteractionHand.MAIN_HAND);
                if (mian != null && book.contains(mian.getType())) {
                    if (reportViolation("(MAIN)")) {
                        event.setCancelled(true);
                        player.getSetbackTeleportUtil().executeNonSimulatingSetback();
                        kickPlayer();
                    }
                }
                ItemStack off = player.getInventory().getItemInHand(InteractionHand.OFF_HAND);
                if (off != null && book.contains(off.getType())) {
                    if (reportViolation("(OFF)")) {
                        event.setCancelled(true);
                        player.getSetbackTeleportUtil().executeNonSimulatingSetback();
                        kickPlayer();
                    }
                }
            }
        }
    }
}
