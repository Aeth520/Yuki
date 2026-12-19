package cn.aeth520.yuki.util.hook;

import org.bukkit.entity.Entity;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Method;

/**
 * Reflection bridge to MythicMobs.
 * <p>
 * A direct {@code io.lumine.mythic.bukkit.MythicBukkit} import causes two problems:
 * <ol>
 *     <li>it adds a hard compile-time dependency on the lumine repository, whose large-file
 *     transfers routinely abort and break the build;</li>
 *     <li>the API package paths and signatures differ between MythicMobs 4.x and 5.x, so a
 *     hard link throws {@code NoClassDefFoundError}.</li>
 * </ol>
 * Only the two methods actually used ({@code isMythicItem} / {@code isMythicMob}) are kept,
 * and all of them are invoked reflectively; a failed lookup silently degrades to {@code false}
 * and never affects the main anti-cheat flow.
 */
public final class MythicMobsReflect {
    private static final String MYTHIC_BUKKIT = "io.lumine.mythic.bukkit.MythicBukkit";

    /** Return value of MythicBukkit.inst() (the MythicBukkit instance); null when resolution fails. */
    private static volatile Object mythicInstance;
    private static volatile boolean resolved;
    private static volatile Method isMythicItem;
    private static volatile Method isMythicMob;

    private MythicMobsReflect() {
    }

    /**
     * Resolves the MythicMobs reflection handles. Idempotent; safe to call repeatedly.
     *
     * @return whether resolution succeeded (success means the handles are usable)
     */
    public static synchronized boolean resolve() {
        if (resolved) {
            return isMythicItem != null || isMythicMob != null;
        }
        resolved = true;
        try {
            final Class<?> mythicBukkit = Class.forName(MYTHIC_BUKKIT);
            mythicInstance = mythicBukkit.getMethod("inst").invoke(null);
            if (mythicInstance == null) {
                return false;
            }

            final Object itemManager = invokeNoArgs(mythicInstance, "getItemManager");
            if (itemManager != null) {
                isMythicItem = findMethod(itemManager.getClass(), "isMythicItem", ItemStack.class);
            }

            final Object mobManager = invokeNoArgs(mythicInstance, "getMobManager");
            if (mobManager != null) {
                isMythicMob = findMethod(mobManager.getClass(), "isMythicMob", Entity.class);
            }
        } catch (Throwable ignored) {
            // MythicMobs is not installed or its version is incompatible: keep every handle null
        }
        return isMythicItem != null || isMythicMob != null;
    }

    /**
     * Checks whether an item is a MythicMobs custom item.
     *
     * @param item the item to test; may be null
     * @return false when MythicMobs is not installed or the test fails
     */
    public static boolean isMythicItem(ItemStack item) {
        if (item == null) {
            return false;
        }
        final Method method = isMythicItem;
        if (method == null || mythicInstance == null) {
            return false;
        }
        try {
            final Object itemManager = invokeNoArgs(mythicInstance, "getItemManager");
            if (itemManager == null) {
                return false;
            }
            return Boolean.TRUE.equals(method.invoke(itemManager, item));
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Checks whether an entity is a MythicMobs mob.
     *
     * @param entity the entity to test; may be null
     * @return false when MythicMobs is not installed or the test fails
     */
    public static boolean isMythicMob(Entity entity) {
        if (entity == null) {
            return false;
        }
        final Method method = isMythicMob;
        if (method == null || mythicInstance == null) {
            return false;
        }
        try {
            final Object mobManager = invokeNoArgs(mythicInstance, "getMobManager");
            if (mobManager == null) {
                return false;
            }
            return Boolean.TRUE.equals(method.invoke(mobManager, entity));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static Object invokeNoArgs(Object target, String name) {
        try {
            return target.getClass().getMethod(name).invoke(target);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Finds a method of the form {@code name(Class)} on the class, its superclasses, or its interfaces,
     * tolerating a mismatch between the implementation signature and the interface signature.
     */
    private static Method findMethod(Class<?> type, String name, Class<?> paramType) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                final Method method = current.getMethod(name, paramType);
                method.setAccessible(true);
                return method;
            } catch (Throwable ignored) {
                // Keep walking up to the superclass
            }
            for (Class<?> anInterface : current.getInterfaces()) {
                try {
                    final Method method = anInterface.getMethod(name, paramType);
                    method.setAccessible(true);
                    return method;
                } catch (Throwable ignored) {
                    // Try the next candidate
                }
            }
        }
        return null;
    }
}
