package cn.aeth520.yuki.check.player.impossible;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;

/**
 * Invalid Digging.
 */
@CheckData(
        name = "ImpossibleDigFace",
        type = CheckType.IMPOSSIBLE,
        configName = "ImpossibleDigFace",
        description = "Invalid Digging",
        experimental = true
)
public final class ImpossibleDigFace extends Check implements PacketCheck {
    public ImpossibleDigFace(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.PLAYER_DIGGING) {
            WrapperPlayClientPlayerDigging dig = new WrapperPlayClientPlayerDigging(event);

            boolean invalid = dig.getAction() == DiggingAction.RELEASE_USE_ITEM && dig.getBlockFace().getFaceValue() == 255;

            if (invalid) {
                if (reportViolation("F= " + dig.getBlockFace().getFaceValue())) {
                    event.setCancelled(true);
                    player.onPacketCancel();
                }
            }
        }
    }
}
