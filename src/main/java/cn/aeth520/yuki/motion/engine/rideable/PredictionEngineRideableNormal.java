package cn.aeth520.yuki.motion.engine.rideable;

import cn.aeth520.yuki.state.movement.MovementFrame;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.motion.engine.PredictionEngineNormal;

import java.util.List;
import java.util.Set;

public final class PredictionEngineRideableNormal extends PredictionEngineNormal {
    private Vec3d movementVector;

    public PredictionEngineRideableNormal(Vec3d movementVector) {
        this.movementVector = movementVector;
    }

    @Override
    public void addJumpsToPossibilities(PlayerSession player, Set<MovementFrame> existingVelocities) {
        PredictionEngineRideableUtils.handleJumps(player, existingVelocities);
    }

    @Override
    public List<MovementFrame> applyInputsToVelocityPossibilities(PlayerSession player, Set<MovementFrame> possibleVectors, float speed) {
        return PredictionEngineRideableUtils.applyInputsToVelocityPossibilities(movementVector, player, possibleVectors, speed);
    }
}
