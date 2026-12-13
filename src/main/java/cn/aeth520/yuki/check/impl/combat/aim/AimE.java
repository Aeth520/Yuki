package cn.aeth520.yuki.check.impl.combat.aim;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.util.update.RotationUpdate;

@CheckData(
        name = "AimE",
        configName = "AimE",
        type = CheckType.AIM,
        description = "Checks for rotations that have been made with wrongful randomization",
        decay = 0.05,
        experimental = true
)
public final class AimE extends Check implements RotationCheck {

    public AimE(PlayerData player) {
        super(player);
    }

    @Override
    public void process(RotationUpdate rotationUpdate) {
        if (player.hasAttackedSince(500L)) {

            if (isExempt(ExemptType.VEHICLE, ExemptType.VEHICLE_SWITCH, ExemptType.TELEPORT)) {
                buffer = 0;
            }

            float deltaYaw = rotationUpdate.getProcessor().getDeltaYaw();
            float optimalYaw = rotationUpdate.getProcessor().getOptimalYaw();
            float lastYaw = rotationUpdate.getProcessor().getLastYaw();
            float lastOptimalYaw = rotationUpdate.getProcessor().getLastOptimalYaw();

            float distOld = MathUtil.getAngleDifference(lastYaw, lastOptimalYaw);
            float dist = MathUtil.getAngleDifference(rotationUpdate.getTo().getYaw(), optimalYaw);

            if (deltaYaw > 40 && distOld > 26 && dist < 15) {
                if (buffer++ > 3) {
                    if (flagAndAlert("old= " + distOld + "\nnow= " + dist)) {
                        player.mitigateDamage();
                    }
                }
            } else {
                rewardBufferAndVL();
            }
        }
    }
}