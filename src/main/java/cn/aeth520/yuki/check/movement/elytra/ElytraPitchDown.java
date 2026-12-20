package cn.aeth520.yuki.check.movement.elytra;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.Collisions;
import cn.aeth520.yuki.util.update.PredictionComplete;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

/**
 * Client flies up looking down.
 */
@CheckData(
        name = "ElytraPitchDown",
        type = CheckType.ELYTRA,
        configName = "ElytraPitchDown",
        description = "client flies up looking down",
        decay = 0.46,
        setback = 9,
        experimental = true
)
public final class ElytraPitchDown extends Check implements PostPredictionCheck {
    public ElytraPitchDown(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (player.pitch > -30) {
            ObjectArrayList<CuboidShape> boxes = new ObjectArrayList<>(9);
            Collisions.getCollisionBoxes(player, player.boundingBox, boxes, false);

            if (isRising(player.predictedVelocity.vector, boxes)) {
                if (reportViolation("")) {
                    applySetbackIfOverThreshold();
                }
            } else {
                decayBufferOrViolations();
            }
        }
    }

    private boolean isRising(Vec3d vector, ObjectArrayList<CuboidShape> boxes) {
        for (CuboidShape box : boxes) {
            if (box.isIntersected(player.boundingBox)) {
                return false;
            }
        }
        return player.isGliding && player.fireworkTracker.getMaxFireworksAppliedPossible() > 0 && vector.getY() > 1.6 && vector.getY() > vector.clone().setY(0).length();
    }
}
