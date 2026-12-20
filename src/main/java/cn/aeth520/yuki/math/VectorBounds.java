package cn.aeth520.yuki.math;

import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.math.vector.Vec3d;

import com.github.retrooper.packetevents.util.Vector3d;

public final class VectorBounds {
    public static Vec3d cutBoxToVector(Vec3d vectorToCutTo, Vec3d min, Vec3d max) {
        CuboidShape box = new CuboidShape(min, max).sort();
        return cutBoxToVector(vectorToCutTo, box);
    }

    public static Vec3d cutBoxToVector(Vec3d vectorCutTo, CuboidShape box) {
        return new Vec3d(Maths.clamp(vectorCutTo.getX(), box.minX, box.maxX),
                Maths.clamp(vectorCutTo.getY(), box.minY, box.maxY),
                Maths.clamp(vectorCutTo.getZ(), box.minZ, box.maxZ));
    }

    public static Vector3d clampVector(Vector3d toClamp) {
        double x = Maths.clamp(toClamp.getX(), -3.0E7D, 3.0E7D);
        double y = Maths.clamp(toClamp.getY(), -2.0E7D, 2.0E7D);
        double z = Maths.clamp(toClamp.getZ(), -3.0E7D, 3.0E7D);

        return new Vector3d(x, y, z);
    }
}
