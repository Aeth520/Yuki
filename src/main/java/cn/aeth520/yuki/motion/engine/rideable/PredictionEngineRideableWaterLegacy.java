package cn.aeth520.yuki.motion.engine.rideable;

import cn.aeth520.yuki.data.movement.MovementFrame;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.motion.engine.PredictionEngineWaterLegacy;

import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.Set;

@RequiredArgsConstructor
public class PredictionEngineRideableWaterLegacy extends PredictionEngineWaterLegacy {
    private final Vec3d movementVector;

    @Override
    public void addJumpsToPossibilities(PlayerData player, Set<MovementFrame> existingVelocities) {
        PredictionEngineRideableUtils.handleJumps(player, existingVelocities);
    }

    @Override
    public List<MovementFrame> applyInputsToVelocityPossibilities(PlayerData player, Set<MovementFrame> possibleVectors, float speed) {
        return PredictionEngineRideableUtils.applyInputsToVelocityPossibilities(movementVector, player, possibleVectors, speed);
    }
}
