package cn.aeth520.yuki.protocol.nms;

import cn.aeth520.yuki.block.collision.datatypes.SimpleCollisionBox;
import cn.aeth520.yuki.data.util.Pair;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.math.VectorUtils;
import cn.aeth520.yuki.math.vector.Vector3dm;
import cn.aeth520.yuki.player.PlayerData;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.world.BlockFace;

public class ReachUtils {
    public static Pair<Vector3dm, BlockFace> calculateIntercept(SimpleCollisionBox self, Vector3dm origin, Vector3dm end) {
        Vector3dm minX = getIntermediateWithXValue(origin, end, self.minX);
        Vector3dm maxX = getIntermediateWithXValue(origin, end, self.maxX);
        Vector3dm minY = getIntermediateWithYValue(origin, end, self.minY);
        Vector3dm maxY = getIntermediateWithYValue(origin, end, self.maxY);
        Vector3dm minZ = getIntermediateWithZValue(origin, end, self.minZ);
        Vector3dm maxZ = getIntermediateWithZValue(origin, end, self.maxZ);

        BlockFace bestFace = null;

        if (!isVecInYZ(self, minX)) minX = null;
        if (!isVecInYZ(self, maxX)) maxX = null;
        if (!isVecInXZ(self, minY)) minY = null;
        if (!isVecInXZ(self, maxY)) maxY = null;
        if (!isVecInXY(self, minZ)) minZ = null;
        if (!isVecInXY(self, maxZ)) maxZ = null;

        Vector3dm best = null;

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

    public static Vector3dm getIntermediateWithXValue(Vector3dm self, Vector3dm other, double x) {
        double deltaX = other.getX() - self.getX();
        double deltaY = other.getY() - self.getY();
        double deltaZ = other.getZ() - self.getZ();

        if (deltaX * deltaX < 1.0000000116860974E-7D) {
            return null;
        } else {
            double t = (x - self.getX()) / deltaX;
            return t >= 0.0D && t <= 1.0D ? new Vector3dm(self.getX() + deltaX * t, self.getY() + deltaY * t, self.getZ() + deltaZ * t) : null;
        }
    }

    public static Vector3dm getIntermediateWithYValue(Vector3dm self, Vector3dm other, double y) {
        double deltaX = other.getX() - self.getX();
        double deltaY = other.getY() - self.getY();
        double deltaZ = other.getZ() - self.getZ();

        if (deltaY * deltaY < 1.0000000116860974E-7D) {
            return null;
        } else {
            double t = (y - self.getY()) / deltaY;
            return t >= 0.0D && t <= 1.0D ? new Vector3dm(self.getX() + deltaX * t, self.getY() + deltaY * t, self.getZ() + deltaZ * t) : null;
        }
    }

    public static Vector3dm getIntermediateWithZValue(Vector3dm self, Vector3dm other, double z) {
        double deltaX = other.getX() - self.getX();
        double deltaY = other.getY() - self.getY();
        double deltaZ = other.getZ() - self.getZ();

        if (deltaZ * deltaZ < 1.0000000116860974E-7D) {
            return null;
        } else {
            double t = (z - self.getZ()) / deltaZ;
            return t >= 0.0D && t <= 1.0D ? new Vector3dm(self.getX() + deltaX * t, self.getY() + deltaY * t, self.getZ() + deltaZ * t) : null;
        }
    }

    private static boolean isVecInYZ(SimpleCollisionBox self, Vector3dm vec) {
        return vec != null && vec.getY() >= self.minY && vec.getY() <= self.maxY && vec.getZ() >= self.minZ && vec.getZ() <= self.maxZ;
    }

    private static boolean isVecInXZ(SimpleCollisionBox self, Vector3dm vec) {
        return vec != null && vec.getX() >= self.minX && vec.getX() <= self.maxX && vec.getZ() >= self.minZ && vec.getZ() <= self.maxZ;
    }

    private static boolean isVecInXY(SimpleCollisionBox self, Vector3dm vec) {
        return vec != null && vec.getX() >= self.minX && vec.getX() <= self.maxX && vec.getY() >= self.minY && vec.getY() <= self.maxY;
    }

    public static Vector3dm getLook(PlayerData player, float yaw, float pitch) {
        if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_12_2)) {
            float cosYaw = player.trigHandler.cos(MathUtil.radians(-yaw) - (float) Math.PI);
            float sinYaw = player.trigHandler.sin(MathUtil.radians(-yaw) - (float) Math.PI);
            float negCosPitch = -player.trigHandler.cos(MathUtil.radians(-pitch));
            float sinPitch = player.trigHandler.sin(MathUtil.radians(-pitch));
            return new Vector3dm(sinYaw * negCosPitch, sinPitch, cosYaw * negCosPitch);
        } else {
            float pitchRadians = MathUtil.radians(pitch);
            float yawRadians = MathUtil.radians(-yaw);
            float cosYaw = player.trigHandler.cos(yawRadians);
            float sinYaw = player.trigHandler.sin(yawRadians);
            float cosPitch = player.trigHandler.cos(pitchRadians);
            float sinPitch = player.trigHandler.sin(pitchRadians);
            return new Vector3dm(sinYaw * cosPitch, -sinPitch, (double) (cosYaw * cosPitch));
        }
    }

    public static boolean isVecInside(SimpleCollisionBox self, Vector3dm vec) {
        return vec.getX() > self.minX
                && vec.getX() < self.maxX
                && (vec.getY() > self.minY
                && vec.getY() < self.maxY
                && vec.getZ() > self.minZ
                && vec.getZ() < self.maxZ);
    }

    public static double getMinReachToBox(PlayerData player, SimpleCollisionBox targetBox) {
        boolean giveMovementThresholdLenience = !player.packetStateData.didLastMovementIncludePosition || player.canSkipTicks();
        if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_8))
            targetBox.expand(0.1);

        double lowest = Double.MAX_VALUE;

        if (giveMovementThresholdLenience) targetBox.expand(player.getMovementThreshold());
        final double[] possibleEyeHeights = player.getPossibleEyeHeights();
        for (double eyes : possibleEyeHeights) {
            Vector3dm from = new Vector3dm(player.x, player.y + eyes, player.z);
            Vector3dm closestPoint = VectorUtils.cutBoxToVector(from, targetBox);
            lowest = Math.min(lowest, closestPoint.distance(from));
        }

        return lowest;
    }
}
