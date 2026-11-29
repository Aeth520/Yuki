package cn.aetheris.yuki.protocol.nms;

import cn.aetheris.yuki.PluginLoader;
import cn.aetheris.yuki.Yuki;
import cn.aetheris.yuki.player.PlayerData;
import cn.aetheris.yuki.util.message.LogUtils;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;
import lombok.SneakyThrows;
import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

/**
 * 物品使用状态（吃/喝/拉弓/举盾）的 NMS 桥接。
 * <p>
 * 设计要点（跨版本 1.8 - 最新）：
 * <ul>
 *     <li>优先走"现代包名"路径：1.20.5 起 CraftBukkit 移除了 {@code v1_XX_RX} 版本化包名，
 *     直接用 {@code org.bukkit.craftbukkit.entity.CraftLivingEntity} + Mojang 映射名。</li>
 *     <li>1.13 - 1.20.4 仍使用版本化包名 + 混淆名，通过 {@link #nmsPackage()} 取包名后查表。</li>
 *     <li>1.8.x 单独处理（{@code v1_8_R*}）。</li>
 *     <li><b>任何解析失败都优雅降级为 no-op / null，绝不抛异常</b>：
 *     旧实现在 default 分支 {@code throw IllegalStateException}，导致 1.20.5+ 非 Paper 服务端
 *     {@code split("\\.")[3]} 越界、注册任务静默失败、后续 NPE 踢人。</li>
 * </ul>
 */
public final class NMSUtils {
    private static ItemUsageReset resetItemUsage;
    private static ItemUsageHandGetter itemUsageHandGetter;

    public static void register() {
        try {
            resetItemUsage = createItemUsageResetFunction();
        } catch (Throwable throwable) {
            resetItemUsage = null;
            LogUtils.exception("无法初始化物品使用重置（该功能已降级为不可用）", throwable);
        }
        try {
            itemUsageHandGetter = createItemUsageHandGetterFunction();
        } catch (Throwable throwable) {
            itemUsageHandGetter = null;
            LogUtils.exception("无法初始化物品使用手探测（该功能已降级为不可用）", throwable);
        }
    }

    @SneakyThrows
    public static void resetItemUsage(@Nullable Player player) {
        if (!PluginLoader.INSTANCE.getConfigManager().isMitigateUseItem()) {
            return;
        }
        if (resetItemUsage == null) {
            return;
        }
        if (player != null) {
            final PlayerData data = PluginLoader.INSTANCE.getPlayerDataManager().getPlayer(PacketEvents.getAPI().getPlayerManager().getUser(player));
            if (data == null) {
                return;
            }

            if (data.isBypass()) {
                return;
            }
            try {
                resetItemUsage.accept(player);
            } catch (Throwable ignored) {
                // 反射调用失败不应影响反作弊主流程
            }
        }
    }

    @SneakyThrows
    public static @Nullable InteractionHand getItemUsageHand(@Nullable Player player) {
        if (player == null || itemUsageHandGetter == null) {
            return null;
        }
        try {
            return itemUsageHandGetter.apply(player);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * 取 1.13 - 1.20.4 时代的版本化 NMS 包名（如 {@code v1_20_R4}）。
     *
     * @return 版本化包名；1.20.5+ 已无该包名，返回 null
     */
    private static @Nullable String nmsPackage() {
        final String[] parts = Bukkit.getServer().getClass().getPackageName().split("\\.");
        // 1.20.5+ 包名是 org.bukkit.craftbukkit（只有 3 段），此处必须防越界
        if (parts.length < 4) {
            return null;
        }
        final String candidate = parts[3];
        return candidate.matches("v\\d+_\\d+_R\\d+") ? candidate : null;
    }

    /**
     * 解析 CraftLivingEntity：优先现代包名，其次版本化包名。
     *
     * @return CraftLivingEntity 类；都不存在时返回 null
     */
    private static @Nullable Class<?> craftLivingEntity() {
        final Class<?> modern = ReflectionUtils.getClass("org.bukkit.craftbukkit.entity.CraftLivingEntity");
        if (modern != null) {
            return modern;
        }
        final String nmsPackage = nmsPackage();
        if (nmsPackage == null) {
            return null;
        }
        return ReflectionUtils.getClass("org.bukkit.craftbukkit." + nmsPackage + ".entity.CraftLivingEntity");
    }

    /**
     * 是否为"现代包名 + Mojang 映射"的服务端（1.20.5+）。
     */
    private static boolean isMojangMapped() {
        return ReflectionUtils.hasClass("org.bukkit.craftbukkit.entity.CraftLivingEntity");
    }

    /**
     * 按候选名依次查找无参方法。
     */
    private static @Nullable Method findNoArgMethod(final @Nullable Class<?> type, final String @NotNull ... candidates) {
        if (type == null) {
            return null;
        }
        for (final String candidate : candidates) {
            try {
                final Method method = type.getDeclaredMethod(candidate);
                method.setAccessible(true);
                return method;
            } catch (Throwable ignored) {
                // 尝试下一个候选名
            }
        }
        return null;
    }

    @SneakyThrows
    private static @Nullable ItemUsageReset createItemUsageResetFunction() {
        final ServerVersion version = Yuki.getInstance().getPacketEventsManager().getServerVersion();

        // ---------- 1.8.x ----------
        if (version.isOlderThan(ServerVersion.V_1_9)) {
            final Class<?> craftHumanEntity = ReflectionUtils.getClass("org.bukkit.craftbukkit.v1_8_R3.entity.CraftHumanEntity");
            if (craftHumanEntity == null) {
                LogUtils.consolePrefixed("&e未能定位 1.8 的 CraftHumanEntity，物品使用重置已禁用。");
                return null;
            }
            final Method getHandle = craftHumanEntity.getMethod("getHandle");
            final Class<?> handleType = getHandle.getReturnType();
            // v1_8_R3 混淆名：clearActiveItem = bV, isUsingItem = bS
            final Method clearActiveItem = findNoArgMethod(handleType, "bV", "clearActiveItem");
            final Method isUsingItem = findNoArgMethod(handleType, "bS", "isUsingItem");
            if (clearActiveItem == null) {
                LogUtils.consolePrefixed("&e未能定位 1.8 的 clearActiveItem，物品使用重置已禁用。");
                return null;
            }

            return player -> {
                final Object handle = getHandle.invoke(player);
                clearActiveItem.invoke(handle);

                if (isUsingItem != null && (boolean) isUsingItem.invoke(handle)) {
                    player.updateInventory();
                }
            };
        }

        // ---------- 1.9 - 最新 ----------
        final Class<?> craftLivingEntity = craftLivingEntity();
        if (craftLivingEntity == null) {
            LogUtils.consolePrefixed("&e未能定位 CraftLivingEntity，物品使用重置已禁用。");
            return null;
        }

        final Method getHandle = craftLivingEntity.getMethod("getHandle");
        final Class<?> handleType = getHandle.getReturnType();

        // 1.19+ 需要同时清 "using item" 标志位
        Method setLivingEntityFlag = null;
        if (version.isNewerThanOrEquals(ServerVersion.V_1_19)) {
            try {
                setLivingEntityFlag = handleType.getDeclaredMethod("setLivingEntityFlag", int.class, boolean.class);
                setLivingEntityFlag.setAccessible(true);
            } catch (Throwable ignored) {
                setLivingEntityFlag = null;
            }
        }

        if (isMojangMapped()) {
            // 1.20.5+：Mojang 映射，方法名稳定。
            // 注意 1.21.7 起 LivingEntity 移除了 clearActiveItem，改为 stopUsingItem()/releaseUsingItem()；
            // 而 CraftLivingEntity 上的 clearActiveItem() 一直存在，且是最省事的入口。
            final Method craftClear = findNoArgMethod(craftLivingEntity, "clearActiveItem");
            final Method handleStop = findNoArgMethod(handleType, "clearActiveItem", "stopUsingItem", "releaseUsingItem");

            if (craftClear == null && handleStop == null) {
                LogUtils.consolePrefixed("&e未能定位 clearActiveItem/stopUsingItem，物品使用重置已禁用。");
                return null;
            }

            final Method flag = version.isNewerThanOrEquals(ServerVersion.V_1_19) ? setLivingEntityFlag : null;
            return player -> {
                if (craftClear != null) {
                    craftClear.invoke(player);
                    return;
                }
                final Object handle = getHandle.invoke(player);
                if (flag != null) {
                    flag.invoke(handle, 1, false);
                }
                handleStop.invoke(handle);
            };
        }

        // 1.13 - 1.20.4：版本化包名 + 混淆名
        final String nmsPackage = nmsPackage();
        if (nmsPackage == null) {
            LogUtils.consolePrefixed("&e无法识别服务端包名，物品使用重置已禁用。");
            return null;
        }

        final String clearActiveItemName = switch (nmsPackage) {
            case "v1_9_R1" -> "cz";
            case "v1_9_R2" -> "cA";
            case "v1_10_R1" -> "cE";
            case "v1_11_R1" -> "cF";
            case "v1_12_R1" -> "cN";
            case "v1_13_R1", "v1_13_R2" -> "da";
            case "v1_14_R1" -> "dp";
            case "v1_15_R1" -> "dH";
            case "v1_16_R1", "v1_16_R2", "v1_16_R3", "v1_17_R1" -> "clearActiveItem";
            case "v1_18_R1" -> "eR";
            case "v1_18_R2" -> "eS";
            case "v1_19_R1" -> "eZ";
            case "v1_19_R2" -> "ff";
            case "v1_19_R3" -> "fk";
            case "v1_20_R1" -> "fo";
            case "v1_20_R2" -> "fs";
            case "v1_20_R3" -> "ft";
            case "v1_20_R4" -> "fB";
            default -> null;
        };

        if (clearActiveItemName == null) {
            LogUtils.consolePrefixed("&e未收录该服务端版本的混淆名（" + nmsPackage + "），物品使用重置已禁用。");
            return null;
        }

        final Method clearActiveItem = findNoArgMethod(handleType, clearActiveItemName, "clearActiveItem");
        if (clearActiveItem == null) {
            LogUtils.consolePrefixed("&e未能定位 clearActiveItem（" + nmsPackage + "），物品使用重置已禁用。");
            return null;
        }

        if (version.isOlderThan(ServerVersion.V_1_19)) {
            return player -> clearActiveItem.invoke(getHandle.invoke(player));
        }

        // 1.19 - 1.20.4 混淆名 "c"
        Method flag = setLivingEntityFlag;
        if (flag == null) {
            try {
                flag = handleType.getDeclaredMethod("c", int.class, boolean.class);
                flag.setAccessible(true);
            } catch (Throwable ignored) {
                flag = null;
            }
        }
        final Method finalFlag = flag;
        return player -> {
            final Object handle = getHandle.invoke(player);
            if (finalFlag != null) {
                finalFlag.invoke(handle, 1, false);
            }
            clearActiveItem.invoke(handle);
        };
    }

    @SneakyThrows
    private static @Nullable ItemUsageHandGetter createItemUsageHandGetterFunction() {
        final ServerVersion version = Yuki.getInstance().getPacketEventsManager().getServerVersion();

        // ---------- Paper 1.16.5+：直接走 Bukkit API ----------
        if (version.isNewerThanOrEquals(ServerVersion.V_1_16_5) && PaperUtils.PAPER) {
            return player -> player.isHandRaised()
                    ? player.getHandRaised() == EquipmentSlot.OFF_HAND
                    ? InteractionHand.OFF_HAND
                    : InteractionHand.MAIN_HAND
                    : null;
        }

        // ---------- 1.8.x ----------
        if (version.isOlderThan(ServerVersion.V_1_9)) {
            final Class<?> craftHumanEntity = ReflectionUtils.getClass("org.bukkit.craftbukkit.v1_8_R3.entity.CraftHumanEntity");
            if (craftHumanEntity == null) {
                return null;
            }
            final Method getHandle = craftHumanEntity.getMethod("getHandle");
            final Method isUsingItem = findNoArgMethod(getHandle.getReturnType(), "bS", "isUsingItem");
            if (isUsingItem == null) {
                return null;
            }
            return player -> (boolean) isUsingItem.invoke(getHandle.invoke(player)) ? InteractionHand.MAIN_HAND : null;
        }

        // ---------- 1.9 - 最新 ----------
        final Class<?> craftLivingEntity = craftLivingEntity();
        if (craftLivingEntity == null) {
            return null;
        }
        final Method getHandle = craftLivingEntity.getMethod("getHandle");
        final Class<?> handleType = getHandle.getReturnType();

        final Method isUsingItem;
        final Method getUsingItemHand;

        if (isMojangMapped()) {
            // 1.20.5+：Mojang 映射
            isUsingItem = findNoArgMethod(handleType, "isUsingItem");
            getUsingItemHand = findNoArgMethod(handleType, "getUsedItemHand");
        } else {
            final String nmsPackage = nmsPackage();
            if (nmsPackage == null) {
                return null;
            }
            final String isUsingItemName = switch (nmsPackage) {
                case "v1_9_R1" -> "cs";
                case "v1_9_R2" -> "ct";
                case "v1_10_R1" -> "cx";
                case "v1_11_R1", "v1_12_R1", "v1_13_R1", "v1_13_R2", "v1_14_R1",
                     "v1_15_R1", "v1_16_R1", "v1_16_R2", "v1_16_R3", "v1_17_R1" -> "isHandRaised";
                case "v1_18_R1" -> "eL";
                case "v1_18_R2" -> "eM";
                case "v1_19_R1" -> "eT";
                case "v1_19_R2" -> "eZ";
                case "v1_19_R3" -> "fe";
                case "v1_20_R1" -> "fi";
                case "v1_20_R2" -> "fm";
                case "v1_20_R3" -> "fn";
                case "v1_20_R4" -> "fv";
                default -> null;
            };
            final String getUsingItemHandName = switch (nmsPackage) {
                case "v1_9_R1" -> "ct";
                case "v1_9_R2" -> "cu";
                case "v1_10_R1" -> "cy";
                case "v1_11_R1" -> "cz";
                case "v1_12_R1" -> "cH";
                case "v1_13_R1", "v1_13_R2", "v1_14_R1" -> "cU";
                case "v1_15_R1", "v1_16_R1", "v1_16_R2", "v1_16_R3", "v1_17_R1" -> "getRaisedHand";
                case "v1_18_R1" -> "eM";
                case "v1_18_R2" -> "eN";
                case "v1_19_R1" -> "eU";
                case "v1_19_R2" -> "fa";
                case "v1_19_R3" -> "ff";
                case "v1_20_R1" -> "fj";
                case "v1_20_R2" -> "fn";
                case "v1_20_R3" -> "fo";
                case "v1_20_R4" -> "fw";
                default -> null;
            };
            if (isUsingItemName == null || getUsingItemHandName == null) {
                LogUtils.consolePrefixed("&e未收录该服务端版本的混淆名（" + nmsPackage + "），物品使用手探测已禁用。");
                return null;
            }
            isUsingItem = findNoArgMethod(handleType, isUsingItemName, "isUsingItem", "isHandRaised");
            getUsingItemHand = findNoArgMethod(handleType, getUsingItemHandName, "getUsedItemHand", "getRaisedHand");
        }

        if (isUsingItem == null || getUsingItemHand == null) {
            LogUtils.consolePrefixed("&e未能定位物品使用手相关方法，物品使用手探测已禁用。");
            return null;
        }

        final Method usingItem = isUsingItem;
        final Method usingHand = getUsingItemHand;
        return player -> {
            final Object handle = getHandle.invoke(player);
            if (!(boolean) usingItem.invoke(handle)) {
                return null;
            }
            final Object hand = usingHand.invoke(handle);
            if (!(hand instanceof Enum<?>)) {
                return null;
            }
            return ((Enum<?>) hand).ordinal() == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        };
    }

    private interface ItemUsageReset {
        void accept(@NotNull Player player) throws Throwable;
    }

    private interface ItemUsageHandGetter {
        InteractionHand apply(@NotNull Player player) throws Throwable;
    }
}
