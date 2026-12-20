package cn.aeth520.yuki.check.combat.rotation;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.RotationUpdate;

/**
 * Yaw acceleration outside the reachable human range.
 */
@CheckData(
        name = "RotationYawAccel",
        type = CheckType.AIM,
        configName = "RotationYawAccel",
        description = "Yaw acceleration outside the reachable human range",
        decay = 0.76,
        experimental = true
)
public final class RotationYawAccel extends Check implements RotationCheck {
    private int maxBuffer;
    private double minDeltaX, maxDeltaXAccel;

    public RotationYawAccel(PlayerSession player) {
        super(player);
    }

    @Override
    public void process(RotationUpdate rotationUpdate) {
        final double deltaYawAccel = rotationUpdate.getProcessor().getYawAccel();
        final double deltaYaw = rotationUpdate.getProcessor().getDeltaYaw();

        if (Math.abs(rotationUpdate.getTo().getPitch()) == 90) {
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

        if (player.getRespawnTick() < 10 || player.getSinceRiptideSpinTick() < 60 || player.packetState.horseInteractCausedForcedRotation) {
            return;
        }

        if (deltaYawAccel <= maxDeltaXAccel && deltaYaw >= minDeltaX) {
            if (buffer++ > maxBuffer) {
                if (reportViolation("accelX= " + deltaYawAccel + "\nrotX= " + deltaYaw)) {
                    player.mitigateDamage();
                    buffer = 0;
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
        maxDeltaXAccel = getConfig().getDoubleElse(getConfigName() + ".max-deltaX-accel", 0.0001D);
    }
}
