package cn.aeth520.yuki.motion.engine;

import cn.aeth520.yuki.state.movement.MovementFrame;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;

import java.util.HashSet;
import java.util.Set;

public class PredictionEngineLava extends PredictionEngine {
    @Override
    public void addJumpsToPossibilities(PlayerSession player, Set<MovementFrame> existingVelocities) {
        for (MovementFrame vector : new HashSet<>(existingVelocities)) {
            if (player.couldSkipTick && vector.isZeroPointZeroThree()) {
                double extraVelFromVertTickSkipUpwards = MathUtil.clamp(player.actualMovement.getY(), vector.vector.clone().getY(), vector.vector.clone().getY() + 0.05f);
                existingVelocities.add(new MovementFrame(vector.vector.clone().setY(extraVelFromVertTickSkipUpwards), vector, MovementFrame.FrameKind.Jump));
            } else {
                existingVelocities.add(new MovementFrame(vector.vector.clone().add(new Vec3d(0, 0.04f, 0)), vector, MovementFrame.FrameKind.Jump));
            }

            if (player.slightlyTouchingLava && player.lastOnGround && !player.onGround) {
                Vec3d withJump = vector.vector.clone();
                super.doJump(player, withJump);
                existingVelocities.add(new MovementFrame(withJump, vector, MovementFrame.FrameKind.Jump));
            }
        }
    }
}
