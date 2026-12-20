package cn.aeth520.yuki.predictionengine.predictions.input;

import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.protocol.nms.vec.Vec2;

/**
 * Input transformer for Minecraft versions below 1.21.5.
 * Uses float-precision clamping via {@code Math.round} and the legacy
 * 0.98F multiplier applied directly to the input vector. State-based
 * modifiers (slowMovement, isSlowedByUsingItem) are applied inline rather
 * than through {@code modifyInput}.
 */
public class FloatInputTransformer implements InputTransformer {
    @Override
    public Vec3d transform(PlayerData player, Vec3d theoreticalInput) {
        float bestPossibleX;
        float bestPossibleZ;

        if (player.isSlowMovement) {
            bestPossibleX = (float) (theoreticalInput.getX() * player.sneakingSpeedMultiplier);
            bestPossibleZ = (float) (theoreticalInput.getZ() * player.sneakingSpeedMultiplier);
        } else {
            bestPossibleX = Math.min(Math.max(-1f, Math.round(theoreticalInput.getX())), 1f);
            bestPossibleZ = Math.min(Math.max(-1f, Math.round(theoreticalInput.getZ())), 1f);
        }

        if (player.packetStateData.isSlowedByUsingItem()) {
            bestPossibleX *= 0.2F;
            bestPossibleZ *= 0.2F;
        }

        Vec3d inputVector = new Vec3d(bestPossibleX, 0, bestPossibleZ);
        inputVector.multiply(0.98F);

        inputVector = new Vec3d((float) inputVector.getX(), (float) inputVector.getY(), (float) inputVector.getZ());

        if (inputVector.lengthSquared() > 1) {
            double magnitude = Math.sqrt(inputVector.getX() * inputVector.getX() + inputVector.getY() * inputVector.getY() + inputVector.getZ() * inputVector.getZ());
            inputVector = new Vec3d(inputVector.getX() / magnitude, inputVector.getY() / magnitude, inputVector.getZ() / magnitude);
        }

        return inputVector;
    }

    @Override
    public Vec2 modifyInput(PlayerData player, Vec2 input) {
        // The float path does not use modifyInput internally. Delegate to the
        // shared modern logic so external callers receive consistent behaviour.
        return ModernInputTransformer.doModifyInput(player, input);
    }
}
