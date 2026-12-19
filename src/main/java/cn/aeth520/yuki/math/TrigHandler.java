package cn.aeth520.yuki.math;

import cn.aeth520.yuki.math.vector.Vector3dm;
import cn.aeth520.yuki.player.PlayerData;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import lombok.Getter;

public class TrigHandler {
    private PlayerData player;
    private double buffer = 0;
    @Getter
    private boolean isVanillaMath = true;

    public TrigHandler(PlayerData player) {
        this.player = player;
    }

    public void toggleShitMath() {
        isVanillaMath = !isVanillaMath;
    }

    public Vector3dm getVanillaMathMovement(Vector3dm wantedMovement, float divisor, float yaw) {
        float sinYaw = VanillaMath.sin(MathUtil.radians(yaw));
        float cosYaw = VanillaMath.cos(MathUtil.radians(yaw));

        float rotatedX = (float) (sinYaw * wantedMovement.getZ() + cosYaw * wantedMovement.getX()) / (sinYaw * sinYaw + cosYaw * cosYaw) / divisor;
        float rotatedZ = (float) (-sinYaw * wantedMovement.getX() + cosYaw * wantedMovement.getZ()) / (sinYaw * sinYaw + cosYaw * cosYaw) / divisor;

        return new Vector3dm(rotatedX, 0, rotatedZ);
    }

    public Vector3dm getFastMathMovement(Vector3dm wantedMovement, float divisor, float yaw) {
        float sinYaw = player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_8)
                ? OptifineFastMath.sin(MathUtil.radians(yaw))
                : LegacyFastMath.sin(MathUtil.radians(yaw));
        float cosYaw = player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_8)
                ? OptifineFastMath.cos(MathUtil.radians(yaw))
                : LegacyFastMath.cos(MathUtil.radians(yaw));

        float rotatedX = (float) (sinYaw * wantedMovement.getZ() + cosYaw * wantedMovement.getX()) / (sinYaw * sinYaw + cosYaw * cosYaw) / divisor;
        float rotatedZ = (float) (-sinYaw * wantedMovement.getX() + cosYaw * wantedMovement.getZ()) / (sinYaw * sinYaw + cosYaw * cosYaw) / divisor;

        return new Vector3dm(rotatedX, 0, rotatedZ);
    }

    public void setOffset(double offset) {

        if (offset == 0 || offset > 1e-3) {
            return;
        }

        if (offset > 1e-5) {
            Vector3dm trueMovement = player.actualMovement.clone().subtract(player.startTickClientVel);
            Vector3dm correctMath = getVanillaMathMovement(trueMovement, 0.1f, player.yaw);
            Vector3dm fastMath = getFastMathMovement(trueMovement, 0.1f, player.yaw);

            correctMath = new Vector3dm(Math.abs(correctMath.getX()), 0, Math.abs(correctMath.getZ()));
            fastMath = new Vector3dm(Math.abs(fastMath.getX()), 0, Math.abs(fastMath.getZ()));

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
        return isVanillaMath ? VanillaMath.sin(f) : (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_8) ? OptifineFastMath.sin(f) : LegacyFastMath.sin(f));
    }

    public float cos(float f) {
        return isVanillaMath ? VanillaMath.cos(f) : (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_8) ? OptifineFastMath.cos(f) : LegacyFastMath.cos(f));
    }
}
