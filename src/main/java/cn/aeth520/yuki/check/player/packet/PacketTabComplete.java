package cn.aeth520.yuki.check.player.packet;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientTabComplete;

/**
 * HackClient TabComplete.
 */
@CheckData(
        name = "PacketTabComplete",
        type = CheckType.BADPACKETS,
        configName = "PacketTabComplete",
        description = "HackClient TabComplete",
        decay = 0.5
)
public final class PacketTabComplete extends Check implements PacketCheck {
    public PacketTabComplete(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.TAB_COMPLETE) {
            WrapperPlayClientTabComplete tabComplete = new WrapperPlayClientTabComplete(event);
            if (tabComplete.getText().startsWith(".") && tabComplete.getText().contains(" ")) {
                if (reportViolation("T= " + tabComplete.getText())) {
                    player.mitigateDamage();
                    event.setCancelled(true);
                    player.onPacketCancel();
                }
            }
        } else {
            decayViolations();
        }
    }
}
