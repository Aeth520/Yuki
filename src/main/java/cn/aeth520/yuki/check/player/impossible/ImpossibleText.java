package cn.aeth520.yuki.check.player.impossible;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientTabComplete;

/**
 * Invalid Impossible Text.
 */
@CheckData(
        name = "ImpossibleText",
        type = CheckType.IMPOSSIBLE,
        configName = "ImpossibleText",
        description = "Invalid Impossible Text"
)
public final class ImpossibleText extends Check implements PacketCheck {
    public ImpossibleText(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.TAB_COMPLETE) {
            WrapperPlayClientTabComplete tabComplete = new WrapperPlayClientTabComplete(event);
            if (tabComplete.getText() == null) {
                if (reportViolation()) {
                    event.setCancelled(true);
                    player.getSetbackTeleportUtil().executeNonSimulatingSetback();
                    kickPlayer();
                }
            }
        }
    }
}
