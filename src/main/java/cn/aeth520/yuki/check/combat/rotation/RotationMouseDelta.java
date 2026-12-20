package cn.aeth520.yuki.check.combat.rotation;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.RotationUpdate;

import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;

/**
 * Rotate like aimassist.
 */
@CheckData(
        name = "RotationMouseDelta",
        type = CheckType.AIM,
        configName = "RotationMouseDelta",
        description = "rotate like aimassist",
        decay = 0.85,
        experimental = true
)
public final class RotationMouseDelta extends Check implements RotationCheck {
    private double randomizerFlawBuffer;
    private double randomizerExtremeBuffer;
    private float lastDeltaYaw;

    public RotationMouseDelta(PlayerSession player) {
        super(player);
    }

    @Override
    public void process(RotationUpdate rotationUpdate) {
        if (isExempt(
                ExemptType.TELEPORT,
                ExemptType.RESPAWN,
                ExemptType.SERVER_SENT_PULLBACK,
                ExemptType.SERVER_SENT_ROTATE,
                ExemptType.ELYTRA_FLYING,
                ExemptType.VEHICLE)
                || player.predictedVelocity.isKnockback()) {
            return;
        }

        if (Math.abs(rotationUpdate.getTo().getPitch()) == 90) {
            return;
        }

        if (player.getTarget() == null || player.getLastTarget() == null) {
            return;
        }

        double distanceNow = player.getTarget().getPossibleCollisionBoxes().distance(player.getBoundingBox());
        double distancePrev = player.getLastTarget().getPossibleCollisionBoxes().distance(player.getBoundingBox());
        if (distancePrev < distanceNow) {
            return;
        }

        if (player.getTarget().getType() != EntityTypes.PLAYER) {
            return;
        }

        float deltaPitch = Math.abs(player.getPitch() - player.getLastPitch());
        float deltaYaw = Math.abs(player.getYaw() - player.getLastYaw());
        float lastDeltaPitch = rotationUpdate.getProcessor().getLastDeltaPitch();

        float pitchDifference = Math.abs(lastDeltaPitch - deltaPitch);
        float yawDifference = Math.abs(lastDeltaYaw - deltaYaw);

        if (deltaYaw > yawDifference
                && yawDifference > 0.3
                && deltaPitch > 0
                && player.calculateSensitivity() > 48
                && deltaPitch <= pitchDifference
                && pitchDifference < 0.1
                && player.hasAttackedSince(500L)) {
            if (buffer++ > 7.5) {
                if (reportViolation("(InvalidMouse)\ndiffx= " + deltaYaw + "\ndiffy= " + deltaPitch + "\ndp= " + deltaPitch)) {
                    player.mitigateDamage();
                }
            } else {
                decayBufferOrViolations();
            }
        }

        if ((deltaPitch > 1.5f || deltaYaw > 3.0f)
                && !rotationUpdate.isCinematicLocked()
                && (player.getPitch() == 0 || player.getPitch() % 0.01f == 0)
                && player.hasAttackedSince(600L)
                && player.calculateSensitivity() > 50) {
            if (randomizerFlawBuffer++ > 3) {
                if (reportViolation("(Randomizer-Flaw)\ndp= " + deltaPitch + "\ndy= " + deltaYaw)) {
                    if (isOverSetbackThreshold()) player.mitigateDamage();
                }
            } else {
                randomizerFlawBuffer = Math.max(randomizerFlawBuffer - getDecay(), 0);
            }
        }

        if (deltaYaw > yawDifference
                && yawDifference > 0.0
                && deltaPitch > 0
                && deltaPitch < 0.02
                && pitchDifference > deltaPitch * 2
                && !rotationUpdate.isCinematicLocked()
                && player.hasAttackedSince(400L)) {
            if (randomizerExtremeBuffer++ > 5) {
                if (reportViolation("(Radomization-Extremerly)\ndiffx= " + deltaYaw + "\ndiffy= " + deltaPitch + "\ndy= " + deltaYaw)) {
                    randomizerExtremeBuffer = 0;
                }
            } else {
                randomizerExtremeBuffer = Math.max(randomizerExtremeBuffer - getDecay(), 0);
            }
        }
        lastDeltaYaw = deltaYaw;
    }
}
