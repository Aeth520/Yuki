package cn.aeth520.yuki.check.combat.rotation;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.check.util.processor.rotateprocessor.RotateProcessor;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.RotationUpdate;

/**
 * Invalid rotation gcd change.
 */
@CheckData(
        name = "RotationGcdShift",
        type = CheckType.AIM,
        configName = "RotationGcdShift",
        description = "invalid rotation gcd change",
        decay = 0.95,
        setback = 8,
        experimental = true
)
public final class RotationGcdShift extends Check implements RotationCheck {

    public RotationGcdShift(PlayerSession player) {
        super(player);
    }

    @Override
    public void process(RotationUpdate update) {
        if (!player.hasAttackedSince(1000L)) {
            return;
        }

        final RotateProcessor processor = update.getProcessor();

        if (update.isCinematicLocked()) return;

        if (isExempt(
                ExemptType.TELEPORT,
                ExemptType.SERVER_SENT_PULLBACK,
                ExemptType.SERVER_SENT_ROTATE,
                ExemptType.ELYTRA_FLYING,
                ExemptType.VEHICLE) || player.packetState.horseInteractCausedForcedRotation
                || !player.isMoving()) {
            return;
        }

        final float deltaYaw = processor.getDeltaYaw() % 360F;
        final float deltaPitch = processor.getDeltaPitch();

        final float lastDeltaYaw = processor.getLastDeltaYaw() % 360F;
        final float lastDeltaPitch = processor.getLastDeltaPitch();

        final double divisorYaw = MathUtil.getGcd((long) (deltaYaw * MathUtil.EXPANDER), (long) (lastDeltaYaw * MathUtil.EXPANDER));
        final double divisorPitch = MathUtil.getGcd((long) (deltaPitch * MathUtil.EXPANDER), (long) (lastDeltaPitch * MathUtil.EXPANDER));

        final double constantYaw = divisorYaw / MathUtil.EXPANDER;
        final double constantPitch = divisorPitch / MathUtil.EXPANDER;

        final double currentX = deltaYaw / constantYaw;
        final double currentY = deltaPitch / constantPitch;

        final double previousX = lastDeltaYaw / constantYaw;
        final double previousY = lastDeltaPitch / constantPitch;

        if (deltaYaw > 0.0 && deltaPitch > 0.0 && deltaYaw < 20.f && deltaPitch < 20.f) {
            final double moduloX = currentX % previousX;
            final double moduloY = currentY % previousY;

            final double floorModuloX = Math.abs(Math.floor(moduloX) - moduloX);
            final double floorModuloY = Math.abs(Math.floor(moduloY) - moduloY);

            final boolean invalidX = moduloX > 90.d && floorModuloX > 0.1;
            final boolean invalidY = moduloY > 90.d && floorModuloY > 0.1;

            final String info = String.format(
                    "mx= %.2f\nmy= %.2f\nfmx= %.2f\nfmy= %.2f",
                    moduloX, moduloY, floorModuloX, floorModuloY
            );

            if (invalidX && invalidY) {
                if (buffer++ > 6) {
                    if (reportViolation(info)) {
                        player.mitigateDamage();
                    }
                }
            } else {
                decayBufferOrViolations();
            }
        }
    }
}
