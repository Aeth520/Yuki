package cn.aetheris.yuki.util.ray;

import org.bukkit.Location;
import org.bukkit.entity.Entity;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 与版本无关的轴对齐包围盒。
 *
 * <p>Bukkit 的 {@code org.bukkit.util.BoundingBox} 从 1.13 才开始提供，
 * {@code Entity#getBoundingBox()} 同样是 1.13+。为了让插件能在 1.8-1.12
 * 上加载，这里用自带的轻量实现替代，并按照
 * “1.13+ Bukkit API → 1.8-1.12 NMS 反射 → 按坐标估算” 的顺序获取实体碰撞箱。</p>
 */
public final class AABB {

    private final double minX;
    private final double minY;
    private final double minZ;
    private final double maxX;
    private final double maxY;
    private final double maxZ;

    public AABB(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        this.minX = Math.min(minX, maxX);
        this.minY = Math.min(minY, maxY);
        this.minZ = Math.min(minZ, maxZ);
        this.maxX = Math.max(minX, maxX);
        this.maxY = Math.max(minY, maxY);
        this.maxZ = Math.max(minZ, maxZ);
    }

    public double getMinX() {
        return this.minX;
    }

    public double getMinY() {
        return this.minY;
    }

    public double getMinZ() {
        return this.minZ;
    }

    public double getMaxX() {
        return this.maxX;
    }

    public double getMaxY() {
        return this.maxY;
    }

    public double getMaxZ() {
        return this.maxZ;
    }

    public double getWidthX() {
        return this.maxX - this.minX;
    }

    public double getHeight() {
        return this.maxY - this.minY;
    }

    public double getWidthZ() {
        return this.maxZ - this.minZ;
    }

    public double getCenterX() {
        return (this.minX + this.maxX) / 2.0D;
    }

    public double getCenterY() {
        return (this.minY + this.maxY) / 2.0D;
    }

    public double getCenterZ() {
        return (this.minZ + this.maxZ) / 2.0D;
    }

    public AABB expand(double x, double y, double z) {
        return new AABB(this.minX - x, this.minY - y, this.minZ - z,
                this.maxX + x, this.maxY + y, this.maxZ + z);
    }

    // ------------------------------------------------------------------
    // 实体包围盒获取
    // ------------------------------------------------------------------

    private static final Map<Class<?>, Method> BUKKIT_BOX_CACHE = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Method> NMS_HANDLE_CACHE = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Method> NMS_BOX_CACHE = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Field[]> NMS_FIELD_CACHE = new ConcurrentHashMap<>();

    /** 标记 1.13+ 的 {@code Entity#getBoundingBox()} 是否可用，避免每次命中都抛异常。 */
    private static volatile Boolean bukkitBoxAvailable;

    /**
     * 获取实体的碰撞箱。任何反射失败都会静默回退到下一层实现，
     * 最坏情况下按坐标估算一个玩家体型的盒子，绝不抛异常。
     */
    public static AABB of(Entity entity) {
        if (entity == null) {
            return new AABB(0, 0, 0, 0, 0, 0);
        }

        AABB box = fromBukkit(entity);
        if (box != null) {
            return box;
        }
        box = fromNms(entity);
        if (box != null) {
            return box;
        }
        return fromLocation(entity);
    }

    private static AABB fromBukkit(Entity entity) {
        if (Boolean.FALSE.equals(bukkitBoxAvailable)) {
            return null;
        }
        try {
            Method method = BUKKIT_BOX_CACHE.computeIfAbsent(entity.getClass(), type -> {
                try {
                    return type.getMethod("getBoundingBox");
                } catch (Throwable ignored) {
                    return null;
                }
            });
            if (method == null) {
                bukkitBoxAvailable = Boolean.FALSE;
                return null;
            }
            Object box = method.invoke(entity);
            bukkitBoxAvailable = Boolean.TRUE;
            if (box == null) {
                return null;
            }
            Class<?> type = box.getClass();
            return new AABB(
                    (Double) type.getMethod("getMinX").invoke(box),
                    (Double) type.getMethod("getMinY").invoke(box),
                    (Double) type.getMethod("getMinZ").invoke(box),
                    (Double) type.getMethod("getMaxX").invoke(box),
                    (Double) type.getMethod("getMaxY").invoke(box),
                    (Double) type.getMethod("getMaxZ").invoke(box)
            );
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * 1.8-1.12 回退：{@code CraftEntity#getHandle()} 得到 NMS 实体，
     * 再读 {@code getBoundingBox()} 返回的 {@code AxisAlignedBB}。
     * 该类的字段在 1.8-1.12 一直是 {@code a}(minX) … {@code f}(maxZ)。
     */
    private static AABB fromNms(Entity entity) {
        try {
            Method handleMethod = NMS_HANDLE_CACHE.computeIfAbsent(entity.getClass(), type -> {
                try {
                    return type.getMethod("getHandle");
                } catch (Throwable ignored) {
                    return null;
                }
            });
            if (handleMethod == null) {
                return null;
            }
            Object handle = handleMethod.invoke(entity);
            if (handle == null) {
                return null;
            }
            Class<?> handleType = handle.getClass();
            Method boxMethod = NMS_BOX_CACHE.computeIfAbsent(handleType, type -> {
                try {
                    return type.getMethod("getBoundingBox");
                } catch (Throwable ignored) {
                    return null;
                }
            });
            if (boxMethod == null) {
                return null;
            }
            Object box = boxMethod.invoke(handle);
            if (box == null) {
                return null;
            }
            Class<?> boxType = box.getClass();
            Field[] fields = NMS_FIELD_CACHE.computeIfAbsent(boxType, type -> {
                try {
                    return new Field[]{
                            type.getField("a"), type.getField("b"), type.getField("c"),
                            type.getField("d"), type.getField("e"), type.getField("f")
                    };
                } catch (Throwable ignored) {
                    return null;
                }
            });
            if (fields == null) {
                return null;
            }
            return new AABB(
                    fields[0].getDouble(box), fields[1].getDouble(box), fields[2].getDouble(box),
                    fields[3].getDouble(box), fields[4].getDouble(box), fields[5].getDouble(box)
            );
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 最坏情况兜底：以实体坐标为中心、按玩家体型估算。 */
    private static AABB fromLocation(Entity entity) {
        Location location = entity.getLocation();
        double halfWidth = 0.3D;
        double height = 1.8D;
        return new AABB(
                location.getX() - halfWidth, location.getY(), location.getZ() - halfWidth,
                location.getX() + halfWidth, location.getY() + height, location.getZ() + halfWidth
        );
    }
}
