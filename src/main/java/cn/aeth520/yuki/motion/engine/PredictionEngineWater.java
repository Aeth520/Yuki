package cn.aeth520.yuki.motion.engine;

import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.state.movement.MovementFrame;
import cn.aeth520.yuki.math.Maths;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.BlockProperties;
import cn.aeth520.yuki.protocol.nms.Collisions;
import cn.aeth520.yuki.protocol.nms.FluidFallingAdjustedMovement;
import cn.aeth520.yuki.protocol.nms.ReachGeometry;
import cn.aeth520.yuki.util.enums.FluidTag;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;

import java.util.HashSet;
import java.util.Set;

public class PredictionEngineWater extends PredictionEngine {
    private boolean isFalling;
    private double playerGravity;
    private float swimmingFriction;

    public static void staticVectorEndOfTick(PlayerSession player, Vec3d vector, float swimmingFriction, double playerGravity, boolean isFalling) {
        vector.multiply(new Vec3d(swimmingFriction, 0.8F, swimmingFriction));
        Vec3d fluidVector = FluidFallingAdjustedMovement.getFluidFallingAdjustedMovement(player, playerGravity, isFalling, vector);
        vector.setX(fluidVector.getX());
        vector.setY(fluidVector.getY());
        vector.setZ(fluidVector.getZ());
    }

    public static Set<MovementFrame> transformSwimmingVectors(PlayerSession player, Set<MovementFrame> base) {
        Set<MovementFrame> swimmingVelocities = new HashSet<>();

        if ((player.wasEyeInWater || player.fluidOnEyes == FluidTag.WATER || player.isSwimming || player.wasSwimming) && !player.inVehicle()) {
            for (MovementFrame vector : base) {
                double lookYAmount = ReachGeometry.getLook(player, player.yaw, player.pitch).getY();
                double scalar = lookYAmount < -0.2 ? 0.085 : 0.06;

                swimmingVelocities.add(vector.returnNewModified(new Vec3d(vector.vector.getX(), vector.vector.getY() + ((lookYAmount - vector.vector.getY()) * scalar), vector.vector.getZ()), MovementFrame.FrameKind.SwimmingSpace));

                swimmingVelocities.add(vector.returnNewModified(vector.vector, MovementFrame.FrameKind.SurfaceSwimming));

            }
            return swimmingVelocities;
        }
        return base;
    }

    public void guessBestMovement(float swimmingSpeed, PlayerSession player, boolean isFalling, double playerGravity, float swimmingFriction) {
        this.isFalling = isFalling;
        this.playerGravity = playerGravity;
        this.swimmingFriction = swimmingFriction;
        super.guessBestMovement(swimmingSpeed, player);
    }

    @Override
    public void addJumpsToPossibilities(PlayerSession player, Set<MovementFrame> existingVelocities) {
        for (MovementFrame vector : new HashSet<>(existingVelocities)) {
            if (player.couldSkipTick && vector.isZeroPointZeroThree()) {
                double extraVelFromVertTickSkipUpwards = Maths.clamp(player.actualMovement.getY(), vector.vector.clone().getY(), vector.vector.clone().getY() + 0.05f);
                existingVelocities.add(new MovementFrame(vector.vector.clone().setY(extraVelFromVertTickSkipUpwards), vector, MovementFrame.FrameKind.Jump));
            } else {
                existingVelocities.add(new MovementFrame(vector.vector.clone().add(new Vec3d(0, 0.04f, 0)), vector, MovementFrame.FrameKind.Jump));
            }

            if (player.slightlyTouchingWater && player.lastOnGround && !player.onGround) {
                Vec3d withJump = vector.vector.clone();
                super.doJump(player, withJump);
                existingVelocities.add(new MovementFrame(withJump, vector, MovementFrame.FrameKind.Jump));
            }
        }
    }

    @Override
    public void endOfTick(PlayerSession player, double playerGravity) {
        super.endOfTick(player, playerGravity);

        boolean falling = player.preMoveY <= 0;
        double gravity = BlockProperties.getEffectiveGravity(player, player.preMoveY);
        for (MovementFrame vector : player.getPossibleVelocitiesMinusKnockback()) {
            staticVectorEndOfTick(player, vector.vector, swimmingFriction, gravity, falling);
        }
    }

    @Override
    public Set<MovementFrame> fetchPossibleStartTickVectors(PlayerSession player) {
        if (player.lastWasClimbing == 0 && player.pointThreeEstimator.isNearClimbable() && (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_14) || !Collisions.isEmpty(player, player.boundingBox.copy().expand(
                player.clientVelocity.getX(), 0, player.clientVelocity.getZ()).expand(0.5, -CuboidShape.COLLISION_EPSILON, 0.5)))) {
            player.lastWasClimbing = FluidFallingAdjustedMovement.getFluidFallingAdjustedMovement(player, playerGravity, isFalling, player.clientVelocity.clone().setY(0.2D * 0.8F)).getY();
        }

        Set<MovementFrame> baseVelocities = super.fetchPossibleStartTickVectors(player);

        return transformSwimmingVectors(player, baseVelocities);
    }
}
