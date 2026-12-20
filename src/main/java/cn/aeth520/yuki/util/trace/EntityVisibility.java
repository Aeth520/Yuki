package cn.aeth520.yuki.util.trace;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.Vector;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Line-of-sight occlusion test.
 *
 * <p>Direct use of the 1.13+ {@code World#rayTraceBlocks(Location, Vector, double,
 * FluidCollisionMode, boolean)}, {@code RayTraceResult} and {@code BoundingBox} types makes the
 * plugin fail to load on 1.8-1.12, where those classes are absent.</p>
 *
 * <p>Resolution order:</p>
 * <ol>
 *     <li>1.13+: reflectively invoke {@code rayTraceBlocks}, matching a direct call exactly;</li>
 *     <li>1.8-1.12 (or reflection failure): step voxel by voxel with DDA and treat the first non-passthrough block as an occluder.</li>
 * </ol>
 */
public final class EntityVisibility {
    private static final Map<Class<?>, Method> RAY_TRACE_CACHE = new ConcurrentHashMap<>();
    private static volatile Boolean rayTraceAvailable;

    /** Cache of the reflective accessors on {@code RayTraceResult}. */
    private static final Map<Class<?>, Method[]> RAY_TRACE_RESULT_CACHE = new ConcurrentHashMap<>();

    private EntityVisibility() {
    }

    public static boolean isEntityVisible(World world, Location observerEyeLoc, AABB targetBox, Set<Material> passthroughMaterials) {
        if (world == null || observerEyeLoc == null || targetBox == null) {
            return true;
        }

        AABB expandedBox = targetBox.expand(0.05D, 0.05D, 0.05D);
        List<Vector> targetPoints = getOptimizedPointsOnBoundingBox(expandedBox);

        for (Vector point : targetPoints) {
            Vector direction = point.clone().subtract(observerEyeLoc.toVector());
            double distance = observerEyeLoc.toVector().distance(point);

            if (direction.lengthSquared() < 0.0001D) {
                return true;
            }
            direction.normalize();

            Block hitBlock = firstOccludingBlock(world, observerEyeLoc, direction, distance, passthroughMaterials);
            if (hitBlock == null) {
                return true;
            }

            if (isSoftMaterial(hitBlock.getType())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Walks the ray and returns the first block that occludes the line of sight, or {@code null}
     * when the ray stays clear.
     */
    private static Block firstOccludingBlock(World world, Location origin, Vector direction, double distance, Set<Material> passthroughMaterials) {
        Block block = reflectedRayTrace(world, origin, direction, distance);
        if (Boolean.TRUE.equals(rayTraceAvailable)) {
            // Reflection succeeded: null means the ray hit no block, so the sight line is clear
            if (block == null) {
                return null;
            }
            return passthroughMaterials.contains(block.getType()) ? null : block;
        }
        // No rayTraceBlocks on this server (1.12 and below) or reflection failed: sample voxels instead
        return voxelTrace(world, origin, direction, distance, passthroughMaterials);
    }

    /**
     * Reflective call to 1.13+ {@code World#rayTraceBlocks(Location, Vector, double, FluidCollisionMode, boolean)}.
     * Returns the hit block, or {@code null} when nothing is hit or the call is unavailable.
     */
    private static Block reflectedRayTrace(World world, Location origin, Vector direction, double distance) {
        if (Boolean.FALSE.equals(rayTraceAvailable)) {
            return null;
        }
        try {
            Method method = RAY_TRACE_CACHE.computeIfAbsent(world.getClass(), type -> {
                for (Method candidate : type.getMethods()) {
                    if (!"rayTraceBlocks".equals(candidate.getName())) {
                        continue;
                    }
                    Class<?>[] params = candidate.getParameterTypes();
                    if (params.length == 5 && params[0] == Location.class && params[1] == Vector.class
                            && params[2] == double.class && params[4] == boolean.class) {
                        return candidate;
                    }
                }
                return null;
            });
            if (method == null) {
                rayTraceAvailable = Boolean.FALSE;
                return null;
            }
            Class<?>[] params = method.getParameterTypes();
            Object[] args = new Object[5];
            args[0] = origin;
            args[1] = direction;
            args[2] = distance;
            // FluidCollisionMode.NEVER: resolved as an enum constant, so no 1.13+ type is referenced
            args[3] = Enum.valueOf((Class<Enum>) params[3].asSubclass(Enum.class), "NEVER");
            args[4] = Boolean.TRUE;
            Object result = method.invoke(world, args);
            rayTraceAvailable = Boolean.TRUE;
            return extractHitBlock(result);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Block extractHitBlock(Object rayTraceResult) {
        if (rayTraceResult == null) {
            return null;
        }
        try {
            Method[] methods = RAY_TRACE_RESULT_CACHE.computeIfAbsent(rayTraceResult.getClass(), type -> {
                try {
                    return new Method[]{type.getMethod("getHitBlock")};
                } catch (Throwable ignored) {
                    return null;
                }
            });
            if (methods == null) {
                return null;
            }
            Object hit = methods[0].invoke(rayTraceResult);
            return hit instanceof Block ? (Block) hit : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * 1.8-1.12 fallback: sample the ray in 0.1-block steps and stop at the first non-passthrough block.
     */
    private static Block voxelTrace(World world, Location origin, Vector direction, double distance, Set<Material> passthroughMaterials) {
        double step = 0.1D;
        double x = origin.getX();
        double y = origin.getY();
        double z = origin.getZ();
        int lastX = Integer.MIN_VALUE;
        int lastY = Integer.MIN_VALUE;
        int lastZ = Integer.MIN_VALUE;

        for (double travelled = 0; travelled <= distance; travelled += step) {
            int bx = (int) Math.floor(x);
            int by = (int) Math.floor(y);
            int bz = (int) Math.floor(z);
            if (bx != lastX || by != lastY || bz != lastZ) {
                lastX = bx;
                lastY = by;
                lastZ = bz;
                if (!world.isChunkLoaded(bx >> 4, bz >> 4)) {
                    return null;
                }
                Block block = world.getBlockAt(bx, by, bz);
                if (block.getType().isOccluding() && !passthroughMaterials.contains(block.getType())) {
                    return block;
                }
            }
            x += direction.getX() * step;
            y += direction.getY() * step;
            z += direction.getZ() * step;
        }
        return null;
    }

    /** Semi-transparent or passable block test: these materials do not fully occlude the sight line. */
    private static boolean isSoftMaterial(Material material) {
        String name = material.name();
        return name.contains("STAIRS")
                || name.contains("WALL")
                || name.contains("TRAPDOOR")
                || name.contains("BUTTON")
                || name.contains("CHAIN")
                || name.contains("BARS")
                || name.contains("PLATE")
                || name.contains("GLASS")
                || name.contains("DOOR")
                || name.contains("CARPET")
                || name.contains("SCULK")
                || name.contains("LCTERN")
                || name.contains("LANTERN")
                || name.contains("BELL")
                || name.contains("REDSTONE");
    }

    private static List<Vector> getOptimizedPointsOnBoundingBox(AABB box) {
        List<Vector> points = new ArrayList<>(5);
        double minX = box.getMinX(), minY = box.getMinY(), minZ = box.getMinZ();
        double maxX = box.getMaxX(), maxY = box.getMaxY(), maxZ = box.getMaxZ();
        double centerX = box.getCenterX();
        double centerY = box.getCenterY();
        double centerZ = box.getCenterZ();

        points.add(new Vector(centerX, centerY, centerZ));
        points.add(new Vector(centerX, maxY, centerZ));
        points.add(new Vector(centerX, minY, centerZ));
        double lowerMidY = minY + box.getHeight() * 0.33D;
        double upperMidY = minY + box.getHeight() * 0.66D;
        points.add(new Vector(minX, lowerMidY, minZ));
        points.add(new Vector(maxX, upperMidY, maxZ));

        return points;
    }
}
