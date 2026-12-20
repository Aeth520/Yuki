package cn.aeth520.yuki.check.combat.rotation;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.check.util.processor.rotateprocessor.RotateProcessor;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.RotationUpdate;

/**
 * Yaw-only rotation while the target sits off the horizontal plane.
 */
@CheckData(
        name = "RotationYawOnly",
        type = CheckType.AIM,
        configName = "RotationYawOnly",
        description = "Yaw-only rotation while the target sits off the horizontal plane",
        decay = 0.25,
        experimental = true
)
public final class RotationYawOnly extends Check implements RotationCheck {
    private double unnaturalBuffer;

    public RotationYawOnly(PlayerSession player) {
        super(player);
    }

    @Override
    public void process(RotationUpdate rotationUpdate) {
        if (!player.hasAttackedSince(800L)) return;

        RotateProcessor processor = rotationUpdate.getProcessor();
        float deltaYaw = processor.getDeltaYaw();
        float deltaPitch = processor.getDeltaPitch();
        float pitch = processor.getPitch();
        float yaw = processor.getYaw();
        float lastYaw = processor.getLastYaw();

        // Player targets must stay in scope: excluding them would leave PvP killaura undetected and
        // restrict the check to mobs.
        if (player.getTarget() == null) return;

        if (player.getTarget() != player.getLastTarget()) {
            buffer = Math.max(0, buffer - getDecay());
            unnaturalBuffer = Math.max(0, unnaturalBuffer - getDecay());
            return;
        }

        double threshold = player.calculateSensitivity() > 130 ? 7 : 3;

        if (deltaYaw > threshold && deltaPitch < 0.01 && Math.abs(pitch) < 89) {
            buffer++;
            unnaturalBuffer = Math.max(0, unnaturalBuffer - getDecay());

            if (buffer > 3) {
                if (reportViolation(String.format("(Sync)\ndy= %.2f\ndp= %.2f\nthreshold= %.1f",
                        deltaYaw, deltaPitch, threshold))) {
                    player.mitigateDamage();
                }
            }

            if (deltaYaw > 170 && Math.abs(yaw - lastYaw) < 1) {
                if (reportViolation("(Change)\ndy= " + deltaYaw)) {
                    player.mitigateDamage();
                }
            }
        } else if (deltaYaw < 0.1 && deltaPitch > threshold) {
            unnaturalBuffer++;
            buffer = Math.max(0, buffer - getDecay());

            if (unnaturalBuffer > 3) {
                if (reportViolation("(Unnatural)\ndp= " + deltaPitch)) {
                    player.mitigateDamage();
                }
            }
        } else {
            buffer = Math.max(0, buffer - getDecay());
            unnaturalBuffer = Math.max(0, unnaturalBuffer - getDecay());
        }
    }
}
