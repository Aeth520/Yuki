package cn.aeth520.yuki.motion.engine;

import cn.aeth520.yuki.state.movement.MovementFrame;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.ReachGeometry;

import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class PredictionEngineElytra extends PredictionEngine {
    public static Vec3d getElytraMovement(PlayerSession player, Vec3d vector, Vec3d lookVector) {
        float yRotRadians = player.pitch * 0.017453292F;
        double horizontalSqrt = Math.sqrt(lookVector.getX() * lookVector.getX() + lookVector.getZ() * lookVector.getZ());
        double horizontalLength = vector.clone().setY(0).length();
        double length = lookVector.length();

        double vertCosRotation = player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_18_2) ? Math.cos(yRotRadians) : player.trigHandler.cos(yRotRadians);
        vertCosRotation = (float) (vertCosRotation * vertCosRotation * Math.min(1.0D, length / 0.4D));

        double recalculatedGravity = player.clientEntities.self.getAttributeValue(Attributes.GRAVITY);
        if (player.clientVelocity.getY() <= 0 && player.clientEntities.getSlowFallingAmplifier().isPresent()) {
            recalculatedGravity = player.getClientVersion().isOlderThan(ClientVersion.V_1_20_5) ? 0.01 : Math.min(recalculatedGravity, 0.01);
        }

        vector.add(new Vec3d(0.0D, recalculatedGravity * (-1.0D + vertCosRotation * 0.75D), 0.0D));
        if (vector.getY() < 0.0D && horizontalSqrt > 0.0D) {
            double diveLift = vector.getY() * -0.1D * vertCosRotation;
            vector.add(new Vec3d(lookVector.getX() * diveLift / horizontalSqrt, diveLift, lookVector.getZ() * diveLift / horizontalSqrt));
        }

        if (yRotRadians < 0.0F && horizontalSqrt > 0.0D) {
            double pitchThrust = horizontalLength * (double) (-player.trigHandler.sin(yRotRadians)) * 0.04D;
            vector.add(new Vec3d(-lookVector.getX() * pitchThrust / horizontalSqrt, pitchThrust * 3.2D, -lookVector.getZ() * pitchThrust / horizontalSqrt));
        }

        if (horizontalSqrt > 0) {
            vector.add(new Vec3d((lookVector.getX() / horizontalSqrt * horizontalLength - vector.getX()) * 0.1D, 0.0D, (lookVector.getZ() / horizontalSqrt * horizontalLength - vector.getZ()) * 0.1D));
        }

        return vector;
    }

    @Override
    public List<MovementFrame> applyInputsToVelocityPossibilities(PlayerSession player, Set<MovementFrame> possibleVectors, float speed) {
        List<MovementFrame> results = new ArrayList<>();

        for (int shitmath = 0; shitmath <= 1; shitmath++, player.trigHandler.toggleShitMath()) {
            Vec3d currentLook = ReachGeometry.getLook(player, player.yaw, player.pitch);
            for (int applyStuckSpeed = 1; applyStuckSpeed >= 0; applyStuckSpeed--) {
                if (applyStuckSpeed == 0 && player.isForceStuckSpeed()) break;
                for (MovementFrame data : possibleVectors) {
                    Vec3d elytraResult = getElytraMovement(player, data.vector.clone(), currentLook);
                    if (applyStuckSpeed != 0) elytraResult.multiply(player.stuckSpeedMultiplier);
                    elytraResult.multiply(new Vec3d(0.99F, 0.98F, 0.99F));
                    MovementFrame modified = data.returnNewModified(elytraResult, MovementFrame.FrameKind.InputResult);
                    modified.input = new Vec3d(0, 0, 0);
                    results.add(modified);
                }
            }
        }

        return results;
    }

    @Override
    public void addJumpsToPossibilities(PlayerSession player, Set<MovementFrame> existingVelocities) {
        new PredictionEngineNormal().addJumpsToPossibilities(player, existingVelocities);
    }
}
