package cn.aeth520.yuki.math;

import cn.aeth520.yuki.block.collision.datatypes.CuboidShape;
import cn.aeth520.yuki.math.vector.Vec3d;

import com.github.retrooper.packetevents.util.Vector3d;

public final class VectorUtils {
    public static Vec3d cutBoxToVector(Vec3d vectorToCutTo, Vec3d min, Vec3d max) {
        CuboidShape box = new CuboidShape(min, max).sort();
        return cutBoxToVector(vectorToCutTo, box);
    }

    public static Vec3d cutBoxToVector(Vec3d vectorCutTo, CuboidShape box) {
        return new Vec3d(MathUtil.clamp(vectorCutTo.getX(), box.minX, box.maxX),
                MathUtil.clamp(vectorCutTo.getY(), box.minY, box.maxY),
                MathUtil.clamp(vectorCutTo.getZ(), box.minZ, box.maxZ));
    }

    public static Vector3d clampVector(Vector3d toClamp) {
        double x = MathUtil.clamp(toClamp.getX(), -3.0E7D, 3.0E7D);
        double y = MathUtil.clamp(toClamp.getY(), -2.0E7D, 2.0E7D);
        double z = MathUtil.clamp(toClamp.getZ(), -3.0E7D, 3.0E7D);

        return new Vector3d(x, y, z);
    }
}
