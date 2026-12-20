package cn.aeth520.yuki.protocol.nms;

import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.state.util.Pair;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.math.VectorUtils;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.world.BlockFace;

public class ReachUtils {
    public static Pair<Vec3d, BlockFace> calculateIntercept(CuboidShape self, Vec3d origin, Vec3d end) {
        Vec3d minX = getIntermediateWithXValue(origin, end, self.minX);
        Vec3d maxX = getIntermediateWithXValue(origin, end, self.maxX);
        Vec3d minY = getIntermediateWithYValue(origin, end, self.minY);
        Vec3d maxY = getIntermediateWithYValue(origin, end, self.maxY);
        Vec3d minZ = getIntermediateWithZValue(origin, end, self.minZ);
        Vec3d maxZ = getIntermediateWithZValue(origin, end, self.maxZ);

        BlockFace bestFace = null;

        if (!isVecInYZ(self, minX)) minX = null;
        if (!isVecInYZ(self, maxX)) maxX = null;
        if (!isVecInXZ(self, minY)) minY = null;
        if (!isVecInXZ(self, maxY)) maxY = null;
        if (!isVecInXY(self, minZ)) minZ = null;
        if (!isVecInXY(self, maxZ)) maxZ = null;

        Vec3d best = null;

        if (minX != null) {
            best = minX;
            bestFace = BlockFace.WEST;
        }

        if (maxX != null && (best == null || origin.distanceSquared(maxX) < origin.distanceSquared(best))) {
            best = maxX;
            bestFace = BlockFace.EAST;
        }

        if (minY != null && (best == null || origin.distanceSquared(minY) < origin.distanceSquared(best))) {
            best = minY;
            bestFace = BlockFace.DOWN;
        }

        if (maxY != null && (best == null || origin.distanceSquared(maxY) < origin.distanceSquared(best))) {
            best = maxY;
            bestFace = BlockFace.UP;
        }

        if (minZ != null && (best == null || origin.distanceSquared(minZ) < origin.distanceSquared(best))) {
            best = minZ;
            bestFace = BlockFace.NORTH;
        }

        if (maxZ != null && (best == null || origin.distanceSquared(maxZ) < origin.distanceSquared(best))) {
            best = maxZ;
            bestFace = BlockFace.SOUTH;
        }

        return new Pair<>(best, bestFace);
    }

    public static Vec3d getIntermediateWithXValue(Vec3d self, Vec3d other, double x) {
        double deltaX = other.getX() - self.getX();
        double deltaY = other.getY() - self.getY();
        double deltaZ = other.getZ() - self.getZ();

        if (deltaX * deltaX < 1.0000000116860974E-7D) {
            return null;
        } else {
            double t = (x - self.getX()) / deltaX;
            return t >= 0.0D && t <= 1.0D ? new Vec3d(self.getX() + deltaX * t, self.getY() + deltaY * t, self.getZ() + deltaZ * t) : null;
        }
    }

    public static Vec3d getIntermediateWithYValue(Vec3d self, Vec3d other, double y) {
        double deltaX = other.getX() - self.getX();
        double deltaY = other.getY() - self.getY();
        double deltaZ = other.getZ() - self.getZ();

        if (deltaY * deltaY < 1.0000000116860974E-7D) {
            return null;
        } else {
            double t = (y - self.getY()) / deltaY;
            return t >= 0.0D && t <= 1.0D ? new Vec3d(self.getX() + deltaX * t, self.getY() + deltaY * t, self.getZ() + deltaZ * t) : null;
        }
    }

    public static Vec3d getIntermediateWithZValue(Vec3d self, Vec3d other, double z) {
        double deltaX = other.getX() - self.getX();
        double deltaY = other.getY() - self.getY();
        double deltaZ = other.getZ() - self.getZ();

        if (deltaZ * deltaZ < 1.0000000116860974E-7D) {
            return null;
        } else {
            double t = (z - self.getZ()) / deltaZ;
            return t >= 0.0D && t <= 1.0D ? new Vec3d(self.getX() + deltaX * t, self.getY() + deltaY * t, self.getZ() + deltaZ * t) : null;
        }
    }

    private static boolean isVecInYZ(CuboidShape self, Vec3d vec) {
        return vec != null && vec.getY() >= self.minY && vec.getY() <= self.maxY && vec.getZ() >= self.minZ && vec.getZ() <= self.maxZ;
    }

    private static boolean isVecInXZ(CuboidShape self, Vec3d vec) {
        return vec != null && vec.getX() >= self.minX && vec.getX() <= self.maxX && vec.getZ() >= self.minZ && vec.getZ() <= self.maxZ;
    }

    private static boolean isVecInXY(CuboidShape self, Vec3d vec) {
        return vec != null && vec.getX() >= self.minX && vec.getX() <= self.maxX && vec.getY() >= self.minY && vec.getY() <= self.maxY;
    }

    public static Vec3d getLook(PlayerSession player, float yaw, float pitch) {
        if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_12_2)) {
            float cosYaw = player.trigHandler.cos(MathUtil.radians(-yaw) - (float) Math.PI);
            float sinYaw = player.trigHandler.sin(MathUtil.radians(-yaw) - (float) Math.PI);
            float negCosPitch = -player.trigHandler.cos(MathUtil.radians(-pitch));
            float sinPitch = player.trigHandler.sin(MathUtil.radians(-pitch));
            return new Vec3d(sinYaw * negCosPitch, sinPitch, cosYaw * negCosPitch);
        } else {
            float pitchRadians = MathUtil.radians(pitch);
            float yawRadians = MathUtil.radians(-yaw);
            float cosYaw = player.trigHandler.cos(yawRadians);
            float sinYaw = player.trigHandler.sin(yawRadians);
            float cosPitch = player.trigHandler.cos(pitchRadians);
            float sinPitch = player.trigHandler.sin(pitchRadians);
            return new Vec3d(sinYaw * cosPitch, -sinPitch, (double) (cosYaw * cosPitch));
        }
    }

    public static boolean isVecInside(CuboidShape self, Vec3d vec) {
        return vec.getX() > self.minX
                && vec.getX() < self.maxX
                && (vec.getY() > self.minY
                && vec.getY() < self.maxY
                && vec.getZ() > self.minZ
                && vec.getZ() < self.maxZ);
    }

    public static double getMinReachToBox(PlayerSession player, CuboidShape targetBox) {
        boolean giveMovementThresholdLenience = !player.packetState.didLastMovementIncludePosition || player.canSkipTicks();
        if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_8))
            targetBox.expand(0.1);

        double lowest = Double.MAX_VALUE;

        if (giveMovementThresholdLenience) targetBox.expand(player.getMovementThreshold());
        final double[] possibleEyeHeights = player.getPossibleEyeHeights();
        for (double eyes : possibleEyeHeights) {
            Vec3d from = new Vec3d(player.x, player.y + eyes, player.z);
            Vec3d closestPoint = VectorUtils.cutBoxToVector(from, targetBox);
            lowest = Math.min(lowest, closestPoint.distance(from));
        }

        return lowest;
    }
}
