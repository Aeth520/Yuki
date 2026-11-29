package cn.aetheris.yuki.util.ray;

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
 * 视线遮挡判定。
 *
 * <p>原实现直接使用 1.13+ 的 {@code World#rayTraceBlocks(Location, Vector, double,
 * FluidCollisionMode, boolean)}、{@code RayTraceResult} 与 {@code BoundingBox}，
 * 在 1.8-1.12 上会因类缺失导致插件无法加载。</p>
 *
 * <p>现在改为：</p>
 * <ol>
 *     <li>1.13+：反射调用 {@code rayTraceBlocks}，行为与旧实现完全一致；</li>
 *     <li>1.8-1.12（或反射失败）：使用逐体素 DDA 步进，遇到非穿透方块即视为遮挡。</li>
 * </ol>
 */
public final class RayTraceUtil {

    private static final Map<Class<?>, Method> RAY_TRACE_CACHE = new ConcurrentHashMap<>();
    private static volatile Boolean rayTraceAvailable;

    /** 反射 {@code RayTraceResult} 的取值方法缓存。 */
    private static final Map<Class<?>, Method[]> RAY_TRACE_RESULT_CACHE = new ConcurrentHashMap<>();

    private RayTraceUtil() {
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
     * 沿射线找到第一个“能挡住视线”的方块；没有则返回 {@code null}。
     */
    private static Block firstOccludingBlock(World world, Location origin, Vector direction, double distance, Set<Material> passthroughMaterials) {
        Block block = reflectedRayTrace(world, origin, direction, distance);
        if (Boolean.TRUE.equals(rayTraceAvailable)) {
            // 反射调用成功：null 表示射线没有命中任何方块，视线通畅
            if (block == null) {
                return null;
            }
            return passthroughMaterials.contains(block.getType()) ? null : block;
        }
        // 服务端没有 rayTraceBlocks（1.12 及以下）或反射失败：退回逐体素采样
        return voxelTrace(world, origin, direction, distance, passthroughMaterials);
    }

    /**
     * 1.13+ 反射调用 {@code World#rayTraceBlocks(Location, Vector, double, FluidCollisionMode, boolean)}。
     * 返回命中方块；未命中或不可用时返回 {@code null}。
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
            // FluidCollisionMode.NEVER：取枚举常量，避免直接引用 1.13+ 类型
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
     * 1.8-1.12 回退：以 0.1 格为步长沿射线采样，命中第一个不可穿透方块。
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

    /** 原实现里的“半透明/可穿透”方块判定，保留原语义。 */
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
        double midY1 = minY + box.getHeight() * 0.33D;
        double midY2 = minY + box.getHeight() * 0.66D;
        points.add(new Vector(minX, midY1, minZ));
        points.add(new Vector(maxX, midY2, maxZ));

        return points;
    }
}
