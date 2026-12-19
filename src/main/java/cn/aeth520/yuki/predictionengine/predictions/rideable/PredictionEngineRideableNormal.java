package cn.aeth520.yuki.predictionengine.predictions.rideable;

import cn.aeth520.yuki.data.movement.VectorData;
import cn.aeth520.yuki.math.vector.Vector3dm;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.predictionengine.predictions.PredictionEngineNormal;

import java.util.List;
import java.util.Set;

public final class PredictionEngineRideableNormal extends PredictionEngineNormal {
    private Vector3dm movementVector;

    public PredictionEngineRideableNormal(Vector3dm movementVector) {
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
