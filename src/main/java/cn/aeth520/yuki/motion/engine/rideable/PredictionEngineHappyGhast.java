package cn.aeth520.yuki.motion.engine.rideable;

import cn.aeth520.yuki.data.movement.MovementFrame;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.motion.engine.PredictionEngineNormal;

import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.Set;

@RequiredArgsConstructor
public class PredictionEngineHappyGhast extends PredictionEngineNormal {
    private final Vec3d movementVector;
    private final double multiplier;

    @Override
    public void endOfTick(PlayerData player, double delta) {
        for (MovementFrame vector : player.getPossibleVelocitiesMinusKnockback()) {
            vector.vector.setX(vector.vector.getX() * multiplier);
            vector.vector.setY(vector.vector.getY() * multiplier);
            vector.vector.setZ(vector.vector.getZ() * multiplier);
        }
    }

    @Override
    public List<MovementFrame> applyInputsToVelocityPossibilities(PlayerData player, Set<MovementFrame> possibleVectors, float speed) {
        return PredictionEngineRideableUtils.applyInputsToVelocityPossibilities(this, movementVector, player, possibleVectors, speed);
    }

    @Override
    public Vec3d getMovementResultFromInput(PlayerData player, Vec3d inputVector, float flyingSpeed, float pitch) {
        float sin = player.trigHandler.sin(pitch * 0.017453292f);
        float cos = player.trigHandler.cos(pitch * 0.017453292f);

        double xResult = inputVector.getX() * cos - inputVector.getZ() * sin;
        double zResult = inputVector.getZ() * cos + inputVector.getX() * sin;

        return new Vec3d(xResult * flyingSpeed, inputVector.getY() * flyingSpeed, zResult * flyingSpeed);
    }

}
