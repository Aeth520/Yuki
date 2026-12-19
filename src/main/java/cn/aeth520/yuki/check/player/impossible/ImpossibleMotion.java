package cn.aeth520.yuki.check.player.impossible;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.ghostblock.GhostBlockUtil;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;

/**
 * Impossible Motion.
 */
@CheckData(
        name = "ImpossibleMotion",
        type = CheckType.IMPOSSIBLE,
        configName = "ImpossibleMotion",
        description = "Impossible Motion",
        decay = 0.55,
        setback = 4,
        experimental = true
)
public final class ImpossibleMotion extends Check implements PacketCheck {
    public ImpossibleMotion(PlayerData player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (isFlying(event.getPacketType())) {
            double motionY = player.lastDeltaY;
            double difference = motionY - 0.42;

            if (isExempt(ExemptType.CLIENT_VERSION
                    , ExemptType.FLYING
                    , ExemptType.BED
                    , ExemptType.VEHICLE
                    , ExemptType.VEHICLE_DIED
                    , ExemptType.SERVER_VERSION
                    , ExemptType.SEEM_WATER
                    , ExemptType.SLIGHTLY_TOUCHING_LIQUID
                    , ExemptType.LIQUID
                    , ExemptType.TELEPORT
                    , ExemptType.VOID
                    , ExemptType.SERVER_SENT_PULLBACK)) return;

            if (player.isGliding) return;

            if (GhostBlockUtil.isGhostBlock(player)) return;

            if (player.predictedVelocity.isKnockback()) return;

            if (player.uncertaintyHandler.isNearGlitchyBlock) return;

            if (player.getSetbackTeleportUtil().insideUnloadedChunk()) return;

            if (motionY != 0.4) return;

            if (Math.abs(difference) < 1.7E-14) {
                if (buffer++ > 3)
                    if (reportViolation("d= " + difference + "\nb= " + buffer)) {

                    }
            }
        } else {
            decayBufferOrViolations();
        }
    }
}
