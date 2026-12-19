package cn.aeth520.yuki.check.player.breaking;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.listener.packets.patch.ResyncWorldUtil;
import cn.aeth520.yuki.player.PlayerData;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;

/**
 * Invalid break diff.
 */
@CheckData(
        name = "BreakNuker",
        type = CheckType.BREAK,
        configName = "BreakNuker",
        description = "Invalid break diff",
        setback = 13,
        experimental = true
)
public final class BreakNuker extends Check implements PacketCheck {
    int ticks;
    int stage;
    int count;
    long lastPacketDelta;

    public BreakNuker(PlayerData player) {
        super(player);
        buffer = 0.0;
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (isExempt(ExemptType.CLIENT_ANTICHEAT)) return;

        if (isFlying(event.getPacketType())) {
            if (stage == 2) {
                buffer -= Math.min(buffer + 1.0, 0.01);
            }
            if (stage == 1) {
                ++ticks;
                stage = 2;
            }
            stage = stage == 2 ? 3 : 0;
        }
        if (event.getPacketType() == PacketType.Play.Client.ANIMATION) {
            buffer = 0;
            decayViolations();
        } else if (event.getPacketType() == PacketType.Play.Client.PLAYER_DIGGING) {
            WrapperPlayClientPlayerDigging digType = new WrapperPlayClientPlayerDigging(event);
            ++count;
            long packetDelta = time() - lastPacketDelta;
            if (packetDelta >= 1000L) {
                lastPacketDelta = time();
                count = 0;
            }
            if (digType.getAction() == DiggingAction.FINISHED_DIGGING) {
                stage = 1;
                buffer -= 1.0E-4;
            }
            if (digType.getAction() != DiggingAction.START_DIGGING && digType.getAction() != DiggingAction.FINISHED_DIGGING) {
                buffer = 0;
            } else if (buffer++ > 3) {
                if (reportViolation("t= Nuker"
                        + "\ndt= " + digType.getAction()
                        + "\nyaw= " + player.yaw
                        + "\npitch= " + player.pitch) && shouldModifyPackets()) {
                    event.setCancelled(true);
                    player.onPacketCancel();
                    ResyncWorldUtil.resyncPosition(player, digType.getBlockPosition(), digType.getSequence());
                    applySetbackIfOverThreshold();
                }
            } else {
                decayBufferOrViolations();
            }
        }
    }
}
