package cn.aeth520.yuki.predictionengine.predictions.input;

import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.protocol.nms.vec.Vec2;

/**
 * Input transformer reserved for future Minecraft versions that switch to
 * double-precision input. Current behaviour mirrors {@link ModernInputTransformer}
 * (Vec2 is still float-backed) but this class is the extension point for
 * double-precision movement math when it becomes necessary.
 */
public class DoubleInputTransformer implements InputTransformer {
    @Override
    public Vec3d transform(PlayerData player, Vec3d theoreticalInput) {
        Vec2 moveVector = new Vec2((float) theoreticalInput.getX(), (float) theoreticalInput.getZ()).normalized();
        Vec2 input = modifyInput(player, moveVector);
        return new Vec3d(input.x(), 0, input.y());
    }

    @Override
    public Vec2 modifyInput(PlayerData player, Vec2 input) {
        return ModernInputTransformer.doModifyInput(player, input);
    }
}
