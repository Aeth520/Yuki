package cn.aeth520.yuki.check.player.breaking;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.BlockBreakCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.BlockBreak;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

/**
 * Check for break noswing.
 */
@CheckData(
        name = "BreakNoSwing",
        type = CheckType.BREAK,
        configName = "BreakNoSwing",
        description = "Check for break noswing",
        decay = 0.85,
        setback = 8
)
public final class BreakNoSwing extends Check implements BlockBreakCheck {
    private boolean sentAnimation;
    private boolean sentBreak;

    public BreakNoSwing(PlayerSession playerSession) {
        super(playerSession);
    }

    @Override
    public void onBlockBreak(BlockBreak blockBreak) {
        if (blockBreak.action != DiggingAction.CANCELLED_DIGGING) {
            sentBreak = true;
        }
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.ANIMATION) {
            sentAnimation = true;
        }

        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            if (sentBreak && !sentAnimation) {
                if (reportViolation()) {
                    event.setCancelled(true);
                    shuffleAboveSetbackVL();
                }
            }

            sentAnimation = sentBreak = false;
        }
    }
}
