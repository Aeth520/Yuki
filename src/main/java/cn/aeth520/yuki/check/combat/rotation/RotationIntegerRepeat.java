package cn.aeth520.yuki.check.combat.rotation;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.RotationUpdate;

/**
 * Patch generic client rotations.
 */
@CheckData(
        name = "RotationIntegerRepeat",
        type = CheckType.AIM,
        configName = "RotationIntegerRepeat",
        description = "Patch generic client rotations",
        decay = 0.85,
        experimental = true
)
public final class RotationIntegerRepeat extends Check implements RotationCheck {
    public RotationIntegerRepeat(PlayerSession player) {
        super(player);
    }

    @Override
    public void process(RotationUpdate rotationUpdate) {
        final float deltaYaw = rotationUpdate.getProcessor().getDeltaYaw();
        final float lastDeltaYaw = rotationUpdate.getProcessor().getLastDeltaYaw();
        final float deltaPitch = rotationUpdate.getProcessor().getDeltaPitch();
        final float lastDeltaPitch = rotationUpdate.getProcessor().getLastDeltaPitch();

        final boolean cinematic = rotationUpdate.isCinematicLocked();

        final boolean flag = deltaYaw > 0.32f
                && deltaPitch > 0.32f
                && deltaYaw < 20.f
                && deltaPitch < 20.f
                && player.hasAttackedSince(1100L)
                && !cinematic;

        if (flag) {
            final float rotationRound = Math.round(deltaYaw) + Math.round(deltaPitch);
            final float previousRotationRound = Math.round(lastDeltaYaw) + Math.round(lastDeltaPitch);

            if (rotationRound == previousRotationRound
                    && Math.round(deltaYaw) == Math.round(lastDeltaYaw)) {
                if (++buffer > 10) {
                    if (reportViolation("r= " + rotationRound + "\npr= " + previousRotationRound + "\ndy= " + rotationUpdate.getProcessor().getDeltaYaw() + "\ndp= " + rotationUpdate.getProcessor().getDeltaPitch())) {
                        player.mitigateDamage();
                        buffer = 0;
                    }
                }
            } else {
                decayBufferOrViolations();
            }
        }
    }
}
