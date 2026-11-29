package cn.aetheris.yuki.util.hook;

import org.bukkit.entity.Entity;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Method;

/**
 * MythicMobs 反射桥接。
 * <p>
 * 原本直接 import {@code io.lumine.mythic.bukkit.MythicBukkit}，这带来两个问题：
 * <ol>
 *     <li>编译期强依赖 lumine 仓库（该仓库经常传大文件中断，导致构建失败）；</li>
 *     <li>MythicMobs 4.x / 5.x 的 API 包路径与签名不一致，硬链接会 NoClassDefFoundError。</li>
 * </ol>
 * 这里只保留实际用到的两个方法（{@code isMythicItem} / {@code isMythicMob}），
 * 全部通过反射调用，解析失败时静默降级为 {@code false}，不影响反作弊主流程。
 */
public final class MythicMobsReflect {

    private static final String MYTHIC_BUKKIT = "io.lumine.mythic.bukkit.MythicBukkit";

    /** MythicBukkit.inst() 的返回值（MythicBukkit 实例），解析失败为 null。 */
    private static volatile Object mythicInstance;
    private static volatile boolean resolved;
    private static volatile Method isMythicItem;
    private static volatile Method isMythicMob;

    private MythicMobsReflect() {
    }

    /**
     * 解析 MythicMobs 反射句柄。幂等，可重复调用。
     *
     * @return 是否解析成功（成功即可用）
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
            // MythicMobs 未安装或版本不匹配：保持全部句柄为 null
        }
        return isMythicItem != null || isMythicMob != null;
    }

    /**
     * 判断物品是否为 MythicMobs 自定义物品。
     *
     * @param item 待判断物品，可为 null
     * @return 未安装 MythicMobs 或判断失败时返回 false
     */
    public static boolean isMythicItem(final ItemStack item) {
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
     * 判断实体是否为 MythicMobs 怪物。
     *
     * @param entity 待判断实体，可为 null
     * @return 未安装 MythicMobs 或判断失败时返回 false
     */
    public static boolean isMythicMob(final Entity entity) {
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

    private static Object invokeNoArgs(final Object target, final String name) {
        try {
            return target.getClass().getMethod(name).invoke(target);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * 在类及其父类/接口中查找形如 {@code name(Class)} 的方法，兼容实现类签名与接口签名不一致的情况。
     */
    private static Method findMethod(final Class<?> type, final String name, final Class<?> paramType) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                final Method method = current.getMethod(name, paramType);
                method.setAccessible(true);
                return method;
            } catch (Throwable ignored) {
                // 继续向父类查找
            }
            for (final Class<?> anInterface : current.getInterfaces()) {
                try {
                    final Method method = anInterface.getMethod(name, paramType);
                    method.setAccessible(true);
                    return method;
                } catch (Throwable ignored) {
                    // 继续
                }
            }
        }
        return null;
    }
}
