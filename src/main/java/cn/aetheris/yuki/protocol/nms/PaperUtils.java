package cn.aetheris.yuki.protocol.nms;

import cn.aetheris.yuki.Yuki;
import cn.aetheris.yuki.util.message.LogUtils;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.lang.reflect.Method;
import java.util.concurrent.CompletableFuture;

public final class PaperUtils {

    public static boolean PAPER;
    public static boolean TICK_END_EVENT;
    private static Boolean nativeSupportAdventureApi;

    public static void register() {
        PAPER = detectPaper();
        TICK_END_EVENT = ReflectionUtils.hasClass("com.destroystokyo.paper.event.server.ServerTickEndEvent");
        LogUtils.consolePrefixed("&7服务端类型检测：&e" + (PAPER ? "Paper 系（含 Paper/Purpur 等分支）" : "Spigot/CraftBukkit 系")
                + "&7，TickEndEvent：&e" + (TICK_END_EVENT ? "可用" : "不可用"));
    }

    /**
     * 检测是否为 Paper 系服务端。
     * <p>
     * 旧实现依赖 {@code com.destroystokyo.paper.PaperConfig} / {@code io.papermc.paper.configuration.Configuration}
     * 两个 Paper 内部实现类，这两个类随时可能被上游清理；一旦清理就会误判为 Spigot，
     * 进而走到 NMSUtils 的版本化包名分支并崩溃。
     * <p>
     * 这里改用 Paper API 自带的稳定特征：{@code Bukkit.getTPS()}（Spigot/CraftBukkit 没有该方法），
     * 再保留旧类探测作为兜底。
     */
    private static boolean detectPaper() {
        try {
            org.bukkit.Bukkit.class.getMethod("getTPS");
            return true;
        } catch (Throwable ignored) {
            // 非 Paper，继续用类探测兜底
        }
        return ReflectionUtils.hasClass("com.destroystokyo.paper.PaperConfig")
                || ReflectionUtils.hasClass("io.papermc.paper.configuration.Configuration")
                || ReflectionUtils.hasClass("io.papermc.paper.configuration.ServerConfiguration");
    }

    @SuppressWarnings("unchecked")
    public static boolean registerTickEndEvent(Listener listener, Runnable runnable) {
        if (TICK_END_EVENT) {
            try {
                Class<?> clazz = ReflectionUtils.getClass("com.destroystokyo.paper.event.server.ServerTickEndEvent");
                if (clazz == null) return false;
                Yuki.getInstance().getServer().getPluginManager().registerEvent((Class<? extends Event>) clazz,
                        listener,
                        EventPriority.NORMAL,
                        (l, event) -> runnable.run(), Yuki.getInstance());
                return true;
            } catch (Exception e) {
                LogUtils.exception("Failed to register tick end event", e);
            }
        }
        return false;
    }

    public static void teleport(Player player, Location location) {
        if (PAPER && Yuki.getInstance().getPacketEventsManager().getServerVersion().isNewerThan(ServerVersion.V_1_14_4)) {
            teleportAsyncSilently(player, location);
        } else {
            player.teleport(location);
        }
    }

    /**
     * 调用 {@code Entity#teleportAsync(Location)}；该方法是 Paper 1.15+ 专属，
     * 必须反射调用，否则在 Spigot/CraftBukkit 上加载类时就会失败。
     */
    private static void teleportAsyncSilently(Entity entity, Location location) {
        try {
            Method method = Entity.class.getMethod("teleportAsync", Location.class);
            method.invoke(entity, location);
        } catch (Throwable ignored) {
            entity.teleport(location);
        }
    }

    public static CompletableFuture<Boolean> teleportAsync(final Entity entity, final Location location) {
        if (!PAPER) {
            return CompletableFuture.completedFuture(entity.teleport(location));
        }
        try {
            Method method = Entity.class.getMethod("teleportAsync", Location.class);
            Object result = method.invoke(entity, location);
            if (result instanceof CompletableFuture<?> future) {
                @SuppressWarnings("unchecked")
                CompletableFuture<Boolean> typed = (CompletableFuture<Boolean>) future;
                return typed;
            }
        } catch (Throwable ignored) {
            // 落到同步传送
        }
        return CompletableFuture.completedFuture(entity.teleport(location));
    }

    
    public static boolean isNativeSupportAdventureApi() {
        if (nativeSupportAdventureApi == null) {
            try {
                Class.forName("net.kyori.adventure.text.Component");
                Player.class.getDeclaredMethod("displayName");
                nativeSupportAdventureApi = true;
            } catch (NoSuchMethodError | ClassNotFoundException | NoSuchMethodException e) {
                nativeSupportAdventureApi = false;
            }
        }

        return nativeSupportAdventureApi;
    }

    /**
     * 读取当前服务端 TPS。
     * <p>
     * 走 PacketEvents 的 {@link SpigotReflectionUtil#getTPS()}，同时兼容
     * Paper 与 Spigot/CraftBukkit，无需区分服务端类型。
     */
    public static double getTPS() {
        return SpigotReflectionUtil.getTPS();
    }

}