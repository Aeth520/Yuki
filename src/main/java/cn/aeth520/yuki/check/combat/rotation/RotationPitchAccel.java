package cn.aeth520.yuki.check.combat.rotation;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.RotationUpdate;

/**
 * Pitch acceleration outside the reachable human range.
 */
@CheckData(
        name = "RotationPitchAccel",
        type = CheckType.AIM,
        configName = "RotationPitchAccel",
        description = "Pitch acceleration outside the reachable human range",
        decay = 0.86,
        setback = 4
)
public final class RotationPitchAccel extends Check implements RotationCheck {
    int maxBuffer;
    double minDeltaY;
    double maxDeltaYAccel;
    double lastDeltaY;

    public RotationPitchAccel(PlayerSession player) {
        super(player);
        lastDeltaY = 0;
    }

    @Override
    public void process(RotationUpdate rotationUpdate) {
        if (player.hasAttackedSince(150L)) {
            double deltaYAccel = rotationUpdate.getProcessor().getPitchAccel();
            double deltaPitch = rotationUpdate.getProcessor().getDeltaPitch();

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

            if (deltaYAccel < maxDeltaYAccel && deltaPitch > minDeltaY) {
                if (buffer++ > maxBuffer) {
                    if (reportViolation("dya= " + deltaYAccel
                            + "\ndy= " + deltaPitch)) {
                        buffer = 0;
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
        minDeltaY = getConfig().getDoubleElse(getConfigName() + ".min-deltaY", 0.4D);
        maxDeltaYAccel = getConfig().getDoubleElse(getConfigName() + ".max-deltaY-accel", 0.1D);
    }
}
