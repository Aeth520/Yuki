package cn.aeth520.yuki.motion.engine;

import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.state.movement.MovementFrame;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.Collisions;
import cn.aeth520.yuki.protocol.nms.JumpPower;

import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.potion.PotionTypes;
import com.github.retrooper.packetevents.protocol.world.states.type.StateTypes;

import java.util.HashSet;
import java.util.OptionalInt;
import java.util.Set;

public class PredictionEngineNormal extends PredictionEngine {
    public static void staticVectorEndOfTick(PlayerSession player, Vec3d vector) {
        double adjustedY = vector.getY();
        final OptionalInt levitation = player.clientEntities.getPotionLevelForPlayer(PotionTypes.LEVITATION);
        if (levitation.isPresent()) {
            adjustedY += (0.05 * (levitation.getAsInt() + 1) - vector.getY()) * 0.2;

            player.fallDistance = 0;
        } else if (player.hasGravity) {
            adjustedY -= player.gravity;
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

        if (!player.inVehicle() && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_17) &&
                player.clientWorld.getBlockType(player.x, player.y, player.z) == StateTypes.POWDER_SNOW) {
            ItemStack boots = player.getInventory().getBoots();
            walkingOnPowderSnow = boots != null && boots.getType() == ItemTypes.LEATHER_BOOTS;
        }

        player.isClimbing = Collisions.onClimbable(player, player.x, player.y, player.z);

        if (player.lastWasClimbing == 0 && (player.pointThreeEstimator.isNearClimbable() || player.isClimbing) && (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_14)
                || !Collisions.isEmpty(player, player.boundingBox.copy().expand(
                player.clientVelocity.getX(), 0, player.clientVelocity.getZ()).expand(0.5, -CuboidShape.COLLISION_EPSILON, 0.5))) || walkingOnPowderSnow) {
            Vec3d ladderVelocity = player.clientVelocity.clone().setY(0.2);
            staticVectorEndOfTick(player, ladderVelocity);
            player.lastWasClimbing = ladderVelocity.getY();
        }

        for (MovementFrame vector : player.getPossibleVelocitiesMinusKnockback()) {
            staticVectorEndOfTick(player, vector.vector);
        }
    }

    @Override
    public Vec3d handleOnClimbable(Vec3d vector, PlayerSession player) {
        if (player.isClimbing) {
            player.fallDistance = 0;

            vector.setX(MathUtil.clamp(vector.getX(), -0.15F, 0.15F));
            vector.setZ(MathUtil.clamp(vector.getZ(), -0.15F, 0.15F));
            vector.setY(Math.max(vector.getY(), -0.15F));

            if (vector.getY() < 0.0 && !(player.clientWorld.getBlockType(player.lastX, player.lastY, player.lastZ) == StateTypes.SCAFFOLDING) && player.isSneaking && !player.isFlying) {
                vector.setY(0.0);
            }
        }

        return vector;
    }
}
