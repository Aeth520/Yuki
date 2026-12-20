package cn.aeth520.yuki.check.combat.velocity;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.player.inventory.InventoryMoveClick;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PredictionComplete;

import org.jetbrains.annotations.NotNull;

/**
 * Velocity drifting away from the server-sent motion.
 */
@CheckData(
        name = "VelocityMotionDrift",
        type = CheckType.VELOCITY,
        configName = "VelocityMotionDrift",
        description = "Velocity drifting away from the server-sent motion",
        decay = 0.65,
        setback = 8,
        experimental = true
)
public class VelocityMotionDrift extends Check implements PostPredictionCheck {
    public VelocityMotionDrift(@NotNull PlayerSession player) {
        super(player);
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (!predictionComplete.isChecked() || predictionComplete.getData().isTeleport()) return;
        if (player.getVelocitySinceTick() == 1) {
            InventoryMoveClick velocityUpdate = player.getCheckManager().getCheck(InventoryMoveClick.class);
            if (velocityUpdate != null) {
                final double deltaXZ = player.getDeltaXZ();

                if (player.getY() % 1 / 8 == 0) {
                    return;
                }

                final boolean exempt = isExempt(
                        ExemptType.LIQUID,
                        ExemptType.CLIMBING,
                        ExemptType.TELEPORT,
                        ExemptType.WEB
                ) || player.isHorizontalCollision()
                        || player.exemptOnGround()
                        || player.getSetbackTeleportUtil().shouldBlockMovement();

                final double percentage = deltaXZ / velocityUpdate.getHorizontalVelocity();
                final boolean invalid = !exempt
                        && (percentage <= 0.2);

                if (invalid) {
                    if (++buffer > 3) {
                        if (reportViolation("p= " + percentage)) {
                            buffer = 0;
                        }
                    }
                } else {
                    buffer = 0;
                }
            }
        }
    }
}
