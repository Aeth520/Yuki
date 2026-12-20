package cn.aeth520.yuki.util.trace;

import org.bukkit.Location;
import org.bukkit.entity.Entity;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Version-independent axis-aligned bounding box.
 *
 * <p>Bukkit's {@code org.bukkit.util.BoundingBox} exists only since 1.13, and
 * {@code Entity#getBoundingBox()} is 1.13+ as well. So that the plugin still loads on 1.8-1.12,
 * this bundled lightweight implementation replaces them and resolves entity hitboxes in the order
 * "1.13+ Bukkit API → 1.8-1.12 NMS reflection → coordinate estimate".</p>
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
    // Entity bounding box lookup
    // ------------------------------------------------------------------

    private static final Map<Class<?>, Method> BUKKIT_BOX_CACHE = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Method> NMS_HANDLE_CACHE = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Method> NMS_BOX_CACHE = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Field[]> NMS_FIELD_CACHE = new ConcurrentHashMap<>();

    /** Flags whether the 1.13+ {@code Entity#getBoundingBox()} is usable, so each hit does not have to throw first. */
    private static volatile Boolean bukkitBoxAvailable;

    /**
     * Returns the entity hitbox. Any reflection failure falls back silently to the next
     * implementation; in the worst case a player-sized box is estimated from the coordinates, and
     * no exception ever escapes.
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
     * 1.8-1.12 fallback: {@code CraftEntity#getHandle()} yields the NMS entity, then read the
     * {@code AxisAlignedBB} returned by {@code getBoundingBox()}.
     * That class keeps its fields as {@code a}(minX) … {@code f}(maxZ) throughout 1.8-1.12.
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

    /** Last-resort fallback: estimate a player-sized box centred on the entity coordinates. */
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
