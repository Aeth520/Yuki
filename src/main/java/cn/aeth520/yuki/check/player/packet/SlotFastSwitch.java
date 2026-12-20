package cn.aeth520.yuki.check.player.packet;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientHeldItemChange;

/**
 * Fast-Switch.
 */
@CheckData(
        name = "SlotFastSwitch",
        type = CheckType.BADPACKETS,
        configName = "SlotFastSwitch",
        description = "Fast-Switch",
        decay = 0.25
)
public final class SlotFastSwitch extends Check implements PacketCheck {
    boolean invalid;

    public SlotFastSwitch(PlayerSession player) {
        super(player);
        invalid = false;
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() == PacketType.Play.Server.HELD_ITEM_CHANGE) {
            invalid = true;
        }
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.HELD_ITEM_CHANGE) {
            final int slot = new WrapperPlayClientHeldItemChange(event).getSlot();

            if ((slot > 8 || slot < 0) && !invalid) {
                if (reportViolation("slot= " + slot)) {
                    event.setCancelled(true);
                    player.onPacketCancel();
                }
            }
            invalid = false;
        }
    }
}
