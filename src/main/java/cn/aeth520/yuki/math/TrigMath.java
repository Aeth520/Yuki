package cn.aeth520.yuki.math;

import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import lombok.Getter;

public class TrigMath {
    private PlayerSession player;
    private double buffer = 0;
    @Getter
    private boolean isVanillaMath = true;

    public TrigMath(PlayerSession player) {
        this.player = player;
    }

    public void toggleShitMath() {
        isVanillaMath = !isVanillaMath;
    }

    public Vec3d getVanillaMathMovement(Vec3d wantedMovement, float divisor, float yaw) {
        float sinYaw = VanillaMath.sin(Maths.radians(yaw));
        float cosYaw = VanillaMath.cos(Maths.radians(yaw));

        float rotatedX = (float) (sinYaw * wantedMovement.getZ() + cosYaw * wantedMovement.getX()) / (sinYaw * sinYaw + cosYaw * cosYaw) / divisor;
        float rotatedZ = (float) (-sinYaw * wantedMovement.getX() + cosYaw * wantedMovement.getZ()) / (sinYaw * sinYaw + cosYaw * cosYaw) / divisor;

        return new Vec3d(rotatedX, 0, rotatedZ);
    }

    public Vec3d getFastMathMovement(Vec3d wantedMovement, float divisor, float yaw) {
        float radians = Maths.radians(yaw);
        float sinYaw;
        float cosYaw;
        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21_11)) {
            sinYaw = V1_21_11OptifineFastMath.sin(radians);
            cosYaw = V1_21_11OptifineFastMath.cos(radians);
        } else if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_8)) {
            sinYaw = OptifineFastMath.sin(radians);
            cosYaw = OptifineFastMath.cos(radians);
        } else {
            sinYaw = LegacyFastMath.sin(radians);
            cosYaw = LegacyFastMath.cos(radians);
        }

        float rotatedX = (float) (sinYaw * wantedMovement.getZ() + cosYaw * wantedMovement.getX()) / (sinYaw * sinYaw + cosYaw * cosYaw) / divisor;
        float rotatedZ = (float) (-sinYaw * wantedMovement.getX() + cosYaw * wantedMovement.getZ()) / (sinYaw * sinYaw + cosYaw * cosYaw) / divisor;

        return new Vec3d(rotatedX, 0, rotatedZ);
    }

    public void setOffset(double offset) {

        if (offset == 0 || offset > 1e-3) {
            return;
        }

        if (offset > 1e-5) {
            Vec3d trueMovement = player.actualMovement.clone().subtract(player.startTickClientVel);
            Vec3d correctMath = getVanillaMathMovement(trueMovement, 0.1f, player.yaw);
            Vec3d fastMath = getFastMathMovement(trueMovement, 0.1f, player.yaw);

            correctMath = new Vec3d(Math.abs(correctMath.getX()), 0, Math.abs(correctMath.getZ()));
            fastMath = new Vec3d(Math.abs(fastMath.getX()), 0, Math.abs(fastMath.getZ()));

            double minCorrectHorizontal = Math.min(correctMath.getX(), correctMath.getZ());

            minCorrectHorizontal = Math.min(minCorrectHorizontal, Math.abs(correctMath.getX() - correctMath.getZ()));

            double minFastMathHorizontal = Math.min(fastMath.getX(), fastMath.getZ());

            minFastMathHorizontal = Math.min(minFastMathHorizontal, Math.abs(fastMath.getX() - fastMath.getZ()));

            boolean newVanilla = minCorrectHorizontal < minFastMathHorizontal;

            buffer += newVanilla != this.isVanillaMath ? 1 : -0.25;

            if (buffer > 5) {
                buffer = 0;
                this.isVanillaMath = !this.isVanillaMath;
            }

            buffer = Math.max(0, buffer);
        }
    }

    public float sin(float f) {
        if (isVanillaMath) {
            return VanillaMath.sin(f);
        }
        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21_11)) {
            return V1_21_11OptifineFastMath.sin(f);
        }
        return player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_8) ? OptifineFastMath.sin(f) : LegacyFastMath.sin(f);
    }

    public float cos(float f) {
        if (isVanillaMath) {
            return VanillaMath.cos(f);
        }
        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21_11)) {
            return V1_21_11OptifineFastMath.cos(f);
        }
        return player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_8) ? OptifineFastMath.cos(f) : LegacyFastMath.cos(f);
    }
}
