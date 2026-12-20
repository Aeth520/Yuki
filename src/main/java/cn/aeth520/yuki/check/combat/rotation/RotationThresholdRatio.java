package cn.aeth520.yuki.check.combat.rotation;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.RotationUpdate;

/**
 * Rotation threshold ratio that only a fixed-step generator reaches.
 */
@CheckData(
        name = "RotationThresholdRatio",
        type = CheckType.AIM,
        configName = "RotationThresholdRatio",
        description = "Rotation threshold ratio that only a fixed-step generator reaches",
        decay = 0.65,
        experimental = true
)
public final class RotationThresholdRatio extends Check implements RotationCheck {
    int maxBuffer;
    double minDeltaY;
    double maxDeltaX;
    double dynamicMaxDeltaX;
    double dynamicMinDeltaY;

    public RotationThresholdRatio(PlayerSession player) {
        super(player);
    }

    @Override
    public void process(RotationUpdate rotationUpdate) {
        double deltaX = rotationUpdate.getProcessor().getDeltaYaw();
        double deltaY = rotationUpdate.getProcessor().getDeltaPitch();

        if (!(Math.abs(rotationUpdate.getTo().getPitch()) < 90)) return;

        if (isExempt(
                ExemptType.TELEPORT,
                ExemptType.SERVER_SENT_PULLBACK,
                ExemptType.SERVER_SENT_ROTATE,
                ExemptType.ELYTRA_FLYING,
                ExemptType.VEHICLE)) {
            return;
        }

        dynamicMaxDeltaX = calculateDynamicMaxDeltaX();
        dynamicMinDeltaY = calculateDynamicMinDeltaY();

        if (!player.hasAttackedSince(250L)) {
            return;
        }

        if (deltaX < dynamicMaxDeltaX && deltaY > dynamicMinDeltaY && shouldModifyPackets()) {
            if (buffer++ > maxBuffer) {
                if (reportViolation("deltaX= " + deltaX
                        + "\ndeltaY= " + deltaY)) {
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
        minDeltaY = getConfig().getDoubleElse(getConfigName() + ".min-deltaY", 1D);
        maxDeltaX = getConfig().getDoubleElse(getConfigName() + ".max-deltaX", 0.0001D);
    }

    private double calculateDynamicMaxDeltaX() {
        return maxDeltaX * (1 + Math.sin(time() / 1000.0));
    }

    private double calculateDynamicMinDeltaY() {
        return minDeltaY * (1 + Math.cos(time() / 1000.0));
    }
}
