package cn.aeth520.yuki.protocol.nms;

import cn.aeth520.yuki.math.vector.Vector3dm;
import cn.aeth520.yuki.player.PlayerData;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;

public final class FluidFallingAdjustedMovement {
    public static Vector3dm getFluidFallingAdjustedMovement(PlayerData player, double d, boolean bl, Vector3dm vec3) {
        if (player.hasGravity && !player.isSprinting) {
            boolean falling = player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_14) ? bl : vec3.getY() < 0;
            double adjustedY = falling && Math.abs(vec3.getY() - 0.005) >= 0.003 && Math.abs(vec3.getY() - d / 16.0) < 0.003
                    ? -0.003
                    : vec3.getY() - d / 16.0;
            return new Vector3dm(vec3.getX(), adjustedY, vec3.getZ());
        }
        return vec3;
    }
}
