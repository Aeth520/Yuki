package cn.aeth520.yuki.motion.engine;

import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.state.movement.MovementFrame;
import cn.aeth520.yuki.math.Maths;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.BlockProperties;
import cn.aeth520.yuki.protocol.nms.Collisions;
import cn.aeth520.yuki.protocol.nms.JumpPower;

import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.potion.PotionTypes;
import com.github.retrooper.packetevents.protocol.world.states.type.StateTypes;
import it.unimi.dsi.fastutil.floats.FloatList;

import java.util.HashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;

public class PredictionEngineNormal extends PredictionEngine {
    private final float blockFriction;

    public PredictionEngineNormal() {
        this(0.6F);
    }

    public PredictionEngineNormal(float blockFriction) {
        this.blockFriction = blockFriction;
    }

    @Override
    public List<MovementFrame> applyInputsToVelocityPossibilities(PlayerSession player, Set<MovementFrame> possibleVectors, float speed) {
        final List<MovementFrame> velocities = super.applyInputsToVelocityPossibilities(player, possibleVectors, speed);
        final FloatList possibleSpeeds = player.clientEntities.getPossiblePlayerSpeeds();
        for (int i = 0; i < possibleSpeeds.size(); i++) {
            final float other = BlockProperties.getFrictionInfluencedSpeed(blockFriction, player, possibleSpeeds.getFloat(i));
            if (other != speed) loopVectors(player, possibleVectors, other, velocities);
        }
        return velocities;
    }

    public static void staticVectorEndOfTick(PlayerSession player, Vec3d vector) {
        staticVectorEndOfTick(player, vector, vector.getY());
    }

    // 1.21.2 之前，慢速下落按移动前的 Y 判断，而不是爬梯把 Y 改成 0.2 之后的值
    public static void staticVectorEndOfTick(PlayerSession player, Vec3d vector, double fallingY) {
        double adjustedY = vector.getY();
        final OptionalInt levitation = player.clientEntities.getPotionLevelForPlayer(PotionTypes.LEVITATION);
        if (levitation.isPresent()) {
            adjustedY += (0.05 * (levitation.getAsInt() + 1) - vector.getY()) * 0.2;

            player.fallDistance = 0;
        } else if (player.hasGravity) {
            adjustedY -= BlockProperties.getEffectiveGravity(player, fallingY);
        }

        vector.setX(vector.getX() * player.friction);
        vector.setY(adjustedY * 0.98F);
        vector.setZ(vector.getZ() * player.friction);
    }

    @Override
    public void addJumpsToPossibilities(PlayerSession player, Set<MovementFrame> existingVelocities) {
        if (player.supportsEndTickPreVia() && !player.packetState.inputSnapshot.jump()) {
            return;
        }

        for (MovementFrame vector : new HashSet<>(existingVelocities)) {
            Vec3d jump = vector.vector.clone();

            if (!player.isFlying) {

                final OptionalInt jumpBoost = player.clientEntities.getPotionLevelForPlayer(PotionTypes.JUMP_BOOST);
                if (((jumpBoost.isEmpty() || jumpBoost.getAsInt() >= 0) && player.onGround) || !player.lastOnGround)
                    return;

                JumpPower.jumpFromGround(player, jump);
            } else {
                jump.add(new Vec3d(0, player.flySpeed * 3, 0));
                if (!player.wasFlying) {
                    Vec3d edgeCaseJump = jump.clone();
                    JumpPower.jumpFromGround(player, edgeCaseJump);
                    existingVelocities.add(vector.returnNewModified(edgeCaseJump, MovementFrame.FrameKind.Jump));
                }
            }

            existingVelocities.add(vector.returnNewModified(jump, MovementFrame.FrameKind.Jump));
        }
    }

    @Override
    public void endOfTick(PlayerSession player, double delta) {
        super.endOfTick(player, delta);

        boolean walkingOnPowderSnow = false;

        // 1.21.5+ 按上一 tick 是否接触细雪判断，而不是看当前脚格
        boolean wasInPowderSnow = player.wasInPowderSnow && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21_5);
        if (!player.inVehicle() && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_17) &&
                (wasInPowderSnow || player.clientWorld.getBlockType(player.x, player.y, player.z) == StateTypes.POWDER_SNOW)) {
            ItemStack boots = player.getInventory().getBoots();
            walkingOnPowderSnow = boots != null && boots.getType() == ItemTypes.LEATHER_BOOTS;
        }

        player.isClimbing = Collisions.onClimbable(player, player.x, player.y, player.z);

        if (player.lastWasClimbing == 0 && (player.pointThreeEstimator.isNearClimbable() || player.isClimbing) && (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_14)
                || !Collisions.isEmpty(player, player.boundingBox.copy().expand(
                player.clientVelocity.getX(), 0, player.clientVelocity.getZ()).expand(0.5, -CuboidShape.COLLISION_EPSILON, 0.5))) || walkingOnPowderSnow) {
            Vec3d ladderVelocity = player.clientVelocity.clone().setY(0.2);
            staticVectorEndOfTick(player, ladderVelocity, slowFallingY(player, player.clientVelocity.getY()));
            player.lastWasClimbing = ladderVelocity.getY();
        }

        for (MovementFrame vector : player.getPossibleVelocitiesMinusKnockback()) {
            staticVectorEndOfTick(player, vector.vector, slowFallingY(player, vector.vector.getY()));
        }
    }

    private double slowFallingY(PlayerSession player, double afterMoveY) {
        return player.getClientVersion().isOlderThan(ClientVersion.V_1_21_2) && !Double.isNaN(player.preMoveY) ? player.preMoveY : afterMoveY;
    }

    @Override
    public Vec3d handleOnClimbable(Vec3d vector, PlayerSession player) {
        if (player.isClimbing) {
            player.fallDistance = 0;

            vector.setX(Maths.clamp(vector.getX(), -0.15F, 0.15F));
            vector.setZ(Maths.clamp(vector.getZ(), -0.15F, 0.15F));
            vector.setY(Math.max(vector.getY(), -0.15F));

            if (vector.getY() < 0.0 && !(player.clientWorld.getBlockType(player.lastX, player.lastY, player.lastZ) == StateTypes.SCAFFOLDING) && player.isSneaking && !player.isFlying) {
                vector.setY(0.0);
            }
        }

        return vector;
    }
}
