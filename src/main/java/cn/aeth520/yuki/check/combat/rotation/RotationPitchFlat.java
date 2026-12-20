package cn.aeth520.yuki.check.combat.rotation;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.RotationUpdate;

/**
 * Weird rotation.
 */
@CheckData(
        name = "RotationPitchFlat",
        type = CheckType.AIM,
        configName = "RotationPitchFlat",
        description = "Weird rotation",
        decay = 0.6,
        experimental = true
)
public final class RotationPitchFlat extends Check implements RotationCheck {
    private int zeroDeltaTicks;

    public RotationPitchFlat(PlayerSession player) {
        super(player);
    }

    @Override
    public void process(RotationUpdate rotationUpdate) {
        final float deltaYaw = rotationUpdate.getProcessor().getDeltaYaw();
        final float deltaPitch = rotationUpdate.getProcessor().getDeltaPitch();

        final float pitch = rotationUpdate.getProcessor().getPitch();
        final float lastPitch = rotationUpdate.getProcessor().getLastPitch();

        if (isExempt(
                ExemptType.TELEPORT,
                ExemptType.SERVER_SENT_PULLBACK,
                ExemptType.SERVER_SENT_ROTATE,
                ExemptType.ELYTRA_FLYING,
                ExemptType.VEHICLE)) {
            return;
        }

        if (player.hasAttackedSince(1000L)) {
            if (deltaPitch == 0.0F) {
                zeroDeltaTicks++;
            } else {
                zeroDeltaTicks = 0;
            }

            if (zeroDeltaTicks <= 40
                    || !(deltaYaw > 3.0F)
                    || !(Math.abs(pitch) < 45.0F)
                    || !(player.deltaXZ > 0.08)) {
                buffer *= 0.75;
            } else if (buffer++ > 8.0) {
                if (reportViolation("now= " + pitch + "\nlast= " + lastPitch)) {
                    decayBufferOrViolations();
                    player.mitigateDamage();
                }
            }
        }
    }
}
