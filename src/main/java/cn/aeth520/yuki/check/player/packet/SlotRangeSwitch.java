package cn.aeth520.yuki.check.player.packet;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

/**
 * Check for big switchitem.
 */
@CheckData(
        name = "SlotRangeSwitch",
        type = CheckType.BADPACKETS,
        configName = "SlotRangeSwitch",
        description = "check for big switchitem",
        decay = 0.25
)
public final class SlotRangeSwitch extends Check implements PacketCheck {
    private int slots;
    private int rangeSwitchBuffer;

    public SlotRangeSwitch(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.HELD_ITEM_CHANGE) {
            slots++;
        }
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            int max = player.getClientVersion().isNewerThan(ClientVersion.V_1_8) ? 12 : 10;

            if (slots > max) {
                if (++rangeSwitchBuffer > 1) {
                    if (reportViolation("s= " + slots)) {
                        event.setCancelled(true);
                        player.onPacketCancel();
                    }
                    rangeSwitchBuffer = 0;
                }
            } else {
                rangeSwitchBuffer = Math.max(0, rangeSwitchBuffer - 1);
            }
            slots = 0;
        }
    }
}
