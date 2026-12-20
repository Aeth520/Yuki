package cn.aeth520.yuki.predictionengine.predictions;

import cn.aeth520.yuki.data.movement.VectorData;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerData;

import java.util.HashSet;
import java.util.Set;

public class PredictionEngineWaterLegacy extends PredictionEngine {
    private float swimmingSpeed;
    private float swimmingFriction;

    public void guessBestMovement(float swimmingSpeed, PlayerData player, float swimmingFriction) {
        this.swimmingSpeed = swimmingSpeed;
        this.swimmingFriction = swimmingFriction;
        super.guessBestMovement(swimmingSpeed, player);
    }

    @Override
    public Vec3d getMovementResultFromInput(PlayerData player, Vec3d inputVector, float speed, float yaw) {
        float inputLength = (float) inputVector.lengthSquared();

        if (inputLength < 1.0E-4F) {
            return new Vec3d();
        }

        inputLength = (float) Math.sqrt(inputLength);
        if (inputLength < 1.0F) {
            inputLength = 1.0F;
        }

        inputVector.multiply(swimmingSpeed / inputLength);

        float sinYaw = player.trigHandler.sin(player.yaw * 0.017453292F);
        float cosYaw = player.trigHandler.cos(player.yaw * 0.017453292F);

        return new Vec3d(inputVector.getX() * cosYaw - inputVector.getZ() * sinYaw,
                inputVector.getY(), inputVector.getZ() * cosYaw + inputVector.getX() * sinYaw);
    }

    @Override
    public void addJumpsToPossibilities(PlayerData player, Set<VectorData> existingVelocities) {
        for (VectorData vector : new HashSet<>(existingVelocities)) {
            existingVelocities.add(new VectorData(vector.vector.clone().add(new Vec3d(0, 0.04f, 0)), vector, VectorData.VectorType.Jump));

            if (player.skippedTickInActualMovement) {
                existingVelocities.add(new VectorData(vector.vector.clone().add(new Vec3d(0, 0.02f, 0)), vector, VectorData.VectorType.Jump));
            }
        }
    }

    @Override
    public void endOfTick(PlayerData player, double playerGravity) {
        super.endOfTick(player, playerGravity);

        for (VectorData vector : player.getPossibleVelocitiesMinusKnockback()) {
            vector.vector.multiply(new Vec3d(swimmingFriction, 0.8F, swimmingFriction));

            vector.vector.setY(vector.vector.getY() - 0.02D);
        }
    }
}
