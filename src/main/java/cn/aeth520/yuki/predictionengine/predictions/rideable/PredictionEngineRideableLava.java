package cn.aeth520.yuki.predictionengine.predictions.rideable;

import cn.aeth520.yuki.data.movement.VectorData;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.predictionengine.predictions.PredictionEngineLava;

import java.util.List;
import java.util.Set;

public final class PredictionEngineRideableLava extends PredictionEngineLava {
    private Vec3d movementVector;

    public PredictionEngineRideableLava(Vec3d movementVector) {
        this.movementVector = movementVector;
    }

    @Override
    public void addJumpsToPossibilities(PlayerData player, Set<VectorData> existingVelocities) {
        PredictionEngineRideableUtils.handleJumps(player, existingVelocities);
    }

    @Override
    public List<VectorData> applyInputsToVelocityPossibilities(PlayerData player, Set<VectorData> possibleVectors, float speed) {
        return PredictionEngineRideableUtils.applyInputsToVelocityPossibilities(movementVector, player, possibleVectors, speed);
    }
}
