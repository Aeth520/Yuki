package cn.aeth520.yuki.check.combat.rotation;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.RotationUpdate;

/**
 * Detects abnormal aim rotation patterns indicative of automation.
 */
@CheckData(
        name = "RotationModuloResidue",
        type = CheckType.AIM,
        configName = "RotationModuloResidue",
        description = "Detects abnormal aim rotation patterns indicative of automation",
        decay = 0.84,
        experimental = true
)
public final class RotationModuloResidue extends Check implements RotationCheck {
    private static final double MODULO_THRESHOLD = 60.0;
    private static final double LINEAR_THRESHOLD = 0.1;
    private static final double GCD_MULTIPLIER = Math.pow(2, 24);
    private static final long GCD_THRESHOLD = 131_072L;
    private static final int BUFFER_MAX = 200;
    private static final int BUFFER_ALERT_THRESHOLD = 6;
    private static final int BUFFER_RESET_VALUE = 4;
    private double moduloCheckBuffer;

    public RotationModuloResidue(PlayerSession player) {
        super(player);
    }

    @Override
    public void process(RotationUpdate rotationUpdate) {
        // Skip cinematic view, consistent with every other aim check: camera smoothing distorts the
        // rotation deltas this check measures.
        if (rotationUpdate.isCinematicLocked()) {
            return;
        }
        checkResiduePattern(rotationUpdate);
        checkResidueDrift(rotationUpdate);
    }

    private void checkResiduePattern(RotationUpdate rotationUpdate) {
        final float deltaYaw = rotationUpdate.getProcessor().getDeltaYaw();
        final float deltaPitch = rotationUpdate.getProcessor().getDeltaPitch();
        final float lastDeltaPitch = rotationUpdate.getProcessor().getLastDeltaPitch();

        final long expandedPitch = (long) (GCD_MULTIPLIER * deltaPitch);
        final long expandedLastPitch = (long) (GCD_MULTIPLIER * lastDeltaPitch);

        final long gcd = MathUtil.getGcd(expandedPitch, expandedLastPitch);
        final boolean validSensitivity = player.calculateSensitivity() > 5;
        final boolean validRotation = isValidRotation(deltaYaw, deltaPitch);

        if (gcd < GCD_THRESHOLD && validRotation && !validSensitivity) {
            handleBufferIncrease();
        } else if (buffer > 0) {
            decayBufferOrViolations();
        }
    }

    private void checkResidueDrift(RotationUpdate rotationUpdate) {
        final float deltaYaw = rotationUpdate.getProcessor().getDeltaYaw();
        final float deltaPitch = rotationUpdate.getProcessor().getDeltaPitch();
        final float lastDeltaYaw = rotationUpdate.getProcessor().getLastDeltaYaw();
        final float lastDeltaPitch = rotationUpdate.getProcessor().getLastDeltaPitch();

        if (!isValidRotation(deltaYaw, deltaPitch)) {
            return;
        }

        final double yawConstant = calculateConstant(deltaYaw, lastDeltaYaw);
        final double pitchConstant = calculateConstant(deltaPitch, lastDeltaPitch);

        final double moduloX = calculateModulo(deltaYaw, yawConstant, lastDeltaYaw);
        final double moduloY = calculateModulo(deltaPitch, pitchConstant, lastDeltaPitch);

        final double floorModX = Math.abs(Math.floor(moduloX) - moduloX);
        final double floorModY = Math.abs(Math.floor(moduloY) - moduloY);

        if (isInvalidModulo(moduloX, floorModX) && isInvalidModulo(moduloY, floorModY)) {
            handleModuloBufferIncrease();
        } else if (moduloCheckBuffer > 0) {
            moduloCheckBuffer = Math.max(moduloCheckBuffer - 2, 0);
        }
    }

    private boolean isValidRotation(float dy, float dp) {
        return dy > 0.25f
                && dp > 0.25f
                && dy < 20.0f
                && dp < 20.0f;
    }

    private double calculateConstant(float current, float previous) {
        final long expandedCurrent = (long) (GCD_MULTIPLIER * current);
        final long expandedPrevious = (long) (GCD_MULTIPLIER * previous);
        return MathUtil.getGcd(expandedCurrent, expandedPrevious) / GCD_MULTIPLIER;
    }

    private double calculateModulo(float delta, double constant, float lastDelta) {
        final double current = delta / constant;
        final double previous = lastDelta / constant;
        return current % previous;
    }

    private boolean isInvalidModulo(double modulo, double floorMod) {
        return modulo > MODULO_THRESHOLD
                && floorMod > LINEAR_THRESHOLD;
    }

    private void handleBufferIncrease() {
        buffer = Math.min(buffer + 1, BUFFER_MAX);
        if (buffer > BUFFER_ALERT_THRESHOLD) {
            if (reportViolation("")) {
                buffer = BUFFER_RESET_VALUE;
            }
        }
    }

    private void handleModuloBufferIncrease() {
        moduloCheckBuffer = Math.min(moduloCheckBuffer + 1, BUFFER_MAX);
        if (moduloCheckBuffer > BUFFER_ALERT_THRESHOLD) {
            if (reportViolation("")) {
                moduloCheckBuffer = BUFFER_RESET_VALUE;
            }
        }
    }
}
