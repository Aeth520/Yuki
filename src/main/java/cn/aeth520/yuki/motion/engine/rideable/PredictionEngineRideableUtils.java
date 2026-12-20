package cn.aeth520.yuki.motion.engine.rideable;

import cn.aeth520.yuki.state.movement.MovementFrame;
import cn.aeth520.yuki.entity.TrackedEntityCamel;
import cn.aeth520.yuki.entity.TrackedEntityHorse;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.motion.engine.PredictionEngine;
import cn.aeth520.yuki.motion.engine.PredictionEngineNormal;
import cn.aeth520.yuki.protocol.nms.BlockProperties;
import cn.aeth520.yuki.protocol.nms.JumpPower;
import cn.aeth520.yuki.protocol.nms.ReachUtils;

import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.potion.PotionTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import lombok.experimental.UtilityClass;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;

@UtilityClass
public final class PredictionEngineRideableUtils {
    public static Set<MovementFrame> handleJumps(PlayerSession player, Set<MovementFrame> possibleVectors) {
        if (!(player.clientEntities.self.getRiding() instanceof TrackedEntityHorse horse))
            return possibleVectors;

        if (horse instanceof TrackedEntityCamel camel) {
            handleCamelDash(player, possibleVectors, camel);
        } else {
            handleHorseJumping(player, possibleVectors, horse);
        }

        if (player.lastOnGround) {
            player.vehicleFrame.horseJump = 0.0F;
            player.vehicleFrame.horseJumping = false;
        }

        return possibleVectors;
    }

    private static void handleCamelDash(PlayerSession player, Set<MovementFrame> possibleVectors, TrackedEntityCamel camel) {
        final boolean wantsToJump = player.vehicleFrame.horseJump > 0.0F && !player.vehicleFrame.horseJumping && player.lastOnGround;
        if (!wantsToJump) return;

        final double jumpFactor = camel.getAttributeValue(Attributes.JUMP_STRENGTH) * JumpPower.getPlayerJumpFactor(player);

        double jumpYVelocity;

        final OptionalInt jumpBoost = player.clientEntities.getPotionLevelForPlayer(PotionTypes.JUMP_BOOST);
        if (jumpBoost.isPresent()) {
            jumpYVelocity = jumpFactor + ((jumpBoost.getAsInt() + 1) * 0.1F);
        } else {
            jumpYVelocity = jumpFactor;
        }

        final double multiplier = (double) (22.2222F * player.vehicleFrame.horseJump) * camel.getAttributeValue(Attributes.MOVEMENT_SPEED) * (double) BlockProperties.getBlockSpeedFactor(player, player.supportBlock, new Vector3d(player.lastX, player.lastY, player.lastZ));
        Vec3d jumpVelocity = ReachUtils.getLook(player, player.yaw, player.pitch).multiply(new Vec3d(1.0, 0.0, 1.0)).normalize().multiply(multiplier).add(new Vec3d(0, (double) (1.4285F * player.vehicleFrame.horseJump) * jumpYVelocity, 0));

        for (MovementFrame movementFrame : possibleVectors) {
            movementFrame.vector.add(jumpVelocity);
        }

        player.vehicleFrame.horseJumping = true;
        player.vehicleFrame.camelDashCooldown = 55;
    }

    private static void handleHorseJumping(PlayerSession player, Set<MovementFrame> possibleVectors, TrackedEntityHorse horse) {

        final boolean wantsToJump = player.vehicleFrame.horseJump > 0.0F && !player.vehicleFrame.horseJumping && player.lastOnGround;
        if (!wantsToJump) return;

        float forwardInput = player.vehicleFrame.vehicleForward;

        if (forwardInput <= 0.0F) {
            forwardInput *= 0.25F;
        }

        double jumpFactor = (float) horse.getAttributeValue(Attributes.JUMP_STRENGTH) * player.vehicleFrame.horseJump * JumpPower.getPlayerJumpFactor(player);
        double jumpVelocity;

        final OptionalInt jumpBoost = player.clientEntities.getPotionLevelForPlayer(PotionTypes.JUMP_BOOST);
        if (jumpBoost.isPresent()) {
            jumpVelocity = jumpFactor + ((jumpBoost.getAsInt() + 1) * 0.1F);
        } else {
            jumpVelocity = jumpFactor;
        }

        player.vehicleFrame.horseJumping = true;

        float sinYaw = player.trigHandler.sin(player.yaw * ((float) Math.PI / 180F));
        float cosYaw = player.trigHandler.cos(player.yaw * ((float) Math.PI / 180F));

        for (MovementFrame movementFrame : possibleVectors) {
            movementFrame.vector.setY(jumpVelocity);
            if (forwardInput > 0.0F) {
                movementFrame.vector.add(new Vec3d(-0.4F * sinYaw * player.vehicleFrame.horseJump, 0.0D, 0.4F * cosYaw * player.vehicleFrame.horseJump));
            }
        }

        player.vehicleFrame.horseJump = 0.0F;
    }

    public static List<MovementFrame> applyInputsToVelocityPossibilities(Vec3d movementVector, PlayerSession player, Set<MovementFrame> possibleVectors, float speed) {
        return applyInputsToVelocityPossibilities(new PredictionEngine(), movementVector, player, possibleVectors, speed);
    }

    public static List<MovementFrame> applyInputsToVelocityPossibilities(PredictionEngine predictionEngine, Vec3d movementVector, PlayerSession player, Set<MovementFrame> possibleVectors, float speed) {
        List<MovementFrame> returnVectors = new ArrayList<>();

        for (MovementFrame possibleLastTickOutput : possibleVectors) {
            for (int applyStuckSpeed = 1; applyStuckSpeed >= 0; applyStuckSpeed--) {
                if (applyStuckSpeed == 0 && player.isForceStuckSpeed()) break;

                MovementFrame result = new MovementFrame(possibleLastTickOutput.vector.clone().add(predictionEngine.getMovementResultFromInput(player, movementVector, speed, player.yaw)), possibleLastTickOutput, MovementFrame.FrameKind.InputResult);
                result.input = new Vec3d(player.vehicleFrame.vehicleForward, 0, player.vehicleFrame.vehicleHorizontal);
                Vec3d vector = result.vector.clone();
                if (applyStuckSpeed != 0) vector.multiply(player.stuckSpeedMultiplier);
                result = result.returnNewModified(vector, MovementFrame.FrameKind.StuckMultiplier);
                result = result.returnNewModified(new PredictionEngineNormal().handleOnClimbable(result.vector.clone(), player), MovementFrame.FrameKind.Climbable);
                returnVectors.add(result);

                result = new MovementFrame(possibleLastTickOutput.vector.clone(), possibleLastTickOutput, MovementFrame.FrameKind.InputResult);
                result.input = new Vec3d(player.vehicleFrame.vehicleForward, 0, player.vehicleFrame.vehicleHorizontal);
                vector = result.vector.clone();
                if (applyStuckSpeed != 0) vector.multiply(player.stuckSpeedMultiplier);
                result = result.returnNewModified(vector, MovementFrame.FrameKind.StuckMultiplier);
                result = result.returnNewModified(new PredictionEngineNormal().handleOnClimbable(result.vector.clone(), player), MovementFrame.FrameKind.Climbable);
                returnVectors.add(result);
            }
        }

        return returnVectors;
    }
}
