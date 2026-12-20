package cn.aeth520.yuki.check.player.pathing;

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
 * The player is using baritone (rotation).
 */
@CheckData(
        name = "BaritoneRotationDelta",
        type = CheckType.BARITONE,
        description = "The player is using baritone (rotation)",
        decay = 0.15,
        setback = 8
)
public final class BaritoneRotationDelta extends Check implements PacketCheck {
    float lastDeltaPitch;

    public BaritoneRotationDelta(PlayerSession playerSession) {
        super(playerSession);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.PLAYER_DIGGING) {
            WrapperPlayClientPlayerDigging digType = new WrapperPlayClientPlayerDigging(event);

            if (digType.getAction() != DiggingAction.CANCELLED_DIGGING
                    && digType.getAction() != DiggingAction.FINISHED_DIGGING) return;

            final double pitch = player.pitch;
            final double lastPitch = player.lastPitch;

            if (Math.abs(pitch) == 90F) return;

            final float deltaPitch = (float) Math.abs(pitch - lastPitch);

            final float delta = Math.abs(lastDeltaPitch - deltaPitch);

            if (delta < .005 && delta > 0) {
                if (reportViolation("delta=" + delta) && shouldModifyPackets()) {
                    applySetbackIfOverThreshold();
                    event.setCancelled(true);
                    player.onPacketCancel();
                }
            }
            lastDeltaPitch = deltaPitch;
        } else {
            decayViolations();
        }
    }
}
