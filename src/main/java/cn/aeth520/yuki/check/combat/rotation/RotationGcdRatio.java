package cn.aeth520.yuki.check.combat.rotation;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.RotationUpdate;

/**
 * Rotation deltas whose greatest common divisor exposes a fixed step.
 */
@CheckData(
        name = "RotationGcdRatio",
        type = CheckType.AIM,
        configName = "RotationGcdRatio",
        description = "Rotation deltas whose greatest common divisor exposes a fixed step",
        decay = 0.65,
        setback = 5,
        experimental = true
)
public final class RotationGcdRatio extends Check implements RotationCheck {
    private double minDeltaX;
    private double maxDeltaXAccel;
    private int maxBuffer;
    private double maxRotationAngle;

    public RotationGcdRatio(PlayerSession player) {
        super(player);
        buffer = 0;
    }

    @Override
    public void process(RotationUpdate rotationUpdate) {
        double deltaX = rotationUpdate.getDeltaXRotABS();
        double deltaXAccel = rotationUpdate.getProcessor().getYawAccel();

        if (!(Math.abs(rotationUpdate.getTo().getPitch()) < 90)) {
            return;
        }

        if (isExempt(
                ExemptType.TELEPORT,
                ExemptType.SERVER_SENT_PULLBACK,
                ExemptType.SERVER_SENT_ROTATE,
                ExemptType.ELYTRA_FLYING,
                ExemptType.VEHICLE)) {
            return;
        }

        if (rotationUpdate.isCinematicLocked()) {
            return;
        }

        double rotationAngle = Math.sqrt(Math.pow(deltaX, 2) + Math.pow(rotationUpdate.getDeltaYRotABS(), 2));

        double gcd = MathUtil.gcd(rotationAngle, maxRotationAngle);
        rotationAngle = rotationAngle / gcd;

        if (player.hasAttackedSince(150L)) {
            if (rotationAngle < maxRotationAngle && deltaXAccel < maxDeltaXAccel && deltaX > minDeltaX) {
                if (buffer++ > maxBuffer) {
                    if (reportViolation("angle= " + rotationAngle + "\ndeltaX= " + deltaX)) {
                        if (isOverSetbackThreshold()) {
                            player.mitigateDamage();
                        }
                    }
                }
            }
        } else {
            decayBufferOrViolations();
        }
    }

    @Override
    public void reload() {
        super.reload();
        maxBuffer = getConfig().getIntElse(getConfigName() + ".buffer", 7);
        minDeltaX = getConfig().getDoubleElse(getConfigName() + ".min-deltaX", 0.4D);
        maxDeltaXAccel = getConfig().getDoubleElse(getConfigName() + ".max-deltaXAccel", 0.1D);
        maxRotationAngle = getConfig().getDoubleElse(getConfigName() + ".max-rotation-angle", 5.0D);
    }
}
