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

import org.jetbrains.annotations.NotNull;

/**
 * Absolute sensitivity-grid rotation validation.
 *
 * <p>Vanilla mouse rotation deltas are always integer multiples of the
 * sensitivity quantum: {@code step = ((s * 0.6 + 0.2)^3 * 8) * 0.15} degrees,
 * because the same fixed camera offset cancels out in deltas. Once the
 * player's sensitivity has been reverse-engineered by RotateProcessor, every
 * mouse-driven rotation delta must lie on that grid.</p>
 *
 * <p>Unlike RotationGcdShift (relative GCD between consecutive deltas), this validates
 * against the <b>absolute</b> grid, catching aimbots whose rotations are
 * internally consistent but never multiples of any real sensitivity quantum
 * (e.g. smooth/interpolated aimbots).</p>
 */
@CheckData(
        name = "RotationSensitivityGrid",
        type = CheckType.AIM,
        configName = "RotationSensitivityGrid",
        description = "Rotation delta not aligned to the reverse-engineered sensitivity grid",
        decay = 0.82,
        experimental = true
)
public final class RotationSensitivityGrid extends Check implements RotationCheck {
    private double gridBuffer;
    private double lastSensitivityMcp = -1;

    public RotationSensitivityGrid(PlayerSession player) {
        super(player);
    }

    @Override
    public void process(@NotNull RotationUpdate u) {
        final RotateProcessor processor = u.getProcessor();

        // Sensitivity must be reverse-engineered with confidence
        final double sensitivityMcp = processor.totalSensitivity;
        if (sensitivityMcp <= 0) {
            gridBuffer = Math.max(0, gridBuffer - 0.5);
            return;
        }
        // Grid re-learned: reset evidence built against the old grid
        if (lastSensitivityMcp > 0 && Math.abs(sensitivityMcp - lastSensitivityMcp) > 1e-6) {
            gridBuffer = 0;
        }
        lastSensitivityMcp = sensitivityMcp;

        // Gates identical to the other rotation checks
        if (updateIsInvalid(u)) {
            gridBuffer = Math.max(0, gridBuffer - 0.25);
            return;
        }

        final float deltaPitch = Math.abs(processor.deltaPitch);
        final float deltaYaw = Math.abs(processor.deltaYaw % 360F);

        // One mouse-count rotation quantum for this sensitivity
        final double step = MathUtil.getGCDValue(sensitivityMcp);
        // Below one quantum the grid carries no information
        final double minDelta = Math.max(step, MathUtil.MINIMUM_DIVISOR);
        if (deltaPitch < minDelta && deltaYaw < minDelta) {
            return;
        }

        // Tolerances: float yaw storage + rounding of the strict sample matching
        final double eps = Math.max(1.0E-3, step * 0.02);

        boolean pitchOff = false;
        boolean yawOff = false;
        if (deltaPitch >= minDelta) {
            pitchOff = !isOnGrid(deltaPitch, step, eps);
        }
        if (deltaYaw >= minDelta) {
            yawOff = !isOnGrid(deltaYaw, step, eps);
        }

        if (pitchOff && yawOff) {
            gridBuffer += 1;
            if (gridBuffer > 8) {
                if (reportViolation(String.format(
                        "step= %.5f dYaw= %.4f dPitch= %.4f sens= %.4f",
                        step, deltaYaw, deltaPitch, sensitivityMcp))) {
                    player.mitigateDamage();
                    gridBuffer = 5; // keep some pressure after a flag
                }
            }
        } else {
            decayBufferOrViolations();
            gridBuffer = Math.max(0, gridBuffer - 0.75);
        }
    }

    /**
     * A vanilla mouse delta must satisfy {@code |delta - round(delta / step) * step| < eps}
     * (near 0 or near step after modulo).
     *
     * <p>The reverse-engineered sensitivity itself carries ~1-3% error (GCD estimation
     * from finite samples), and that error is amplified linearly by the implied mouse
     * count: a 20-count delta with a 1.5% step error drifts 0.3 quantum off the grid,
     * far beyond any fixed epsilon. The tolerance must therefore scale with the
     * implied count, not stay a fixed fraction of one quantum.</p>
     */
    private static boolean isOnGrid(double delta, double step, double eps) {
        final double count = delta / step;
        final double nearest = Math.round(count);
        // absolute floor (sub-quantum float noise) + relative tolerance (sens error, 2.5%)
        final double allowedCounts = Math.max(eps / step, 0.025 * Math.max(nearest, 1.0));
        return Math.abs(count - nearest) <= allowedCounts;
    }

    private boolean updateIsInvalid(RotationUpdate u) {
        if (u.isCinematicLocked()) return true;
        if (Math.abs(u.getTo().getPitch()) >= 89.9F) return true;
        if (!player.hasAttackedSince(1000L)) return true;
        if (!player.isMoving()) return true;
        return isExempt(
                ExemptType.TELEPORT,
                ExemptType.SERVER_SENT_PULLBACK,
                ExemptType.SERVER_SENT_ROTATE,
                ExemptType.ELYTRA_FLYING,
                ExemptType.VEHICLE);
    }
}
