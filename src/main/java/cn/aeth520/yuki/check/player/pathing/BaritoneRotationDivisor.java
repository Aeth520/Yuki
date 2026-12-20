package cn.aeth520.yuki.check.player.pathing;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.RotationUpdate;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

/**
 * The player is using baritone (rotation).
 */
@CheckData(
        name = "BaritoneRotationDivisor",
        type = CheckType.BARITONE,
        description = "The player is using baritone (rotation)",
        decay = 0.5
)
public final class BaritoneRotationDivisor extends Check implements RotationCheck, PacketCheck {
    double lastDivisor;
    boolean checking;
    boolean waitForBreak;
    boolean canCheck;

    public BaritoneRotationDivisor(PlayerSession player) {
        super(player);
        canCheck = false;
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            if (isExempt(ExemptType.TELEPORT)) {
                return;
            }
            canCheck = true;
        } else if (event.getPacketType() == PacketType.Play.Client.PLAYER_DIGGING && canCheck) {
            WrapperPlayClientPlayerDigging digging = new WrapperPlayClientPlayerDigging(event);
            if (player.gamemode == GameMode.CREATIVE
                    || player.gamemode == GameMode.SPECTATOR) return;

            if (digging.getAction() == DiggingAction.START_DIGGING) {
                waitForBreak = false;
                if (checking) {
                    if ((lastDivisor > 0 && lastDivisor < 0.009) || lastDivisor > 10) {
                        waitForBreak = true;
                    } else buffer = Math.max(0, buffer - getDecay());
                }

                checking = false;
            } else if (digging.getAction() == DiggingAction.CANCELLED_DIGGING
                    || digging.getAction() == DiggingAction.FINISHED_DIGGING) {
                if (waitForBreak) {
                    if (buffer++ > 10) {
                        reportViolation("divisor= " + lastDivisor);
                        buffer = 0.0;
                    }
                }
                waitForBreak = false;
            } else {
                decayBufferOrViolations();
            }
        }
    }

    @Override
    public void process(RotationUpdate rotationUpdate) {
        float deltaPitch = rotationUpdate.getProcessor().getDeltaPitch();
        float lastDeltaPitch = rotationUpdate.getProcessor().getLastDeltaPitch();
        if (deltaPitch > 0.1 && lastDeltaPitch > 0.1) {
            checking = true;
            long expanded = (long) (deltaPitch * MathUtil.EXPANDER);
            long lastExpanded = (long) (lastDeltaPitch * MathUtil.EXPANDER);

            long gcd = MathUtil.gcd_eac(expanded, lastExpanded);

            lastDivisor = gcd / MathUtil.EXPANDER;
        }
    }
}
