package cn.aeth520.yuki.protocol.nms;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.util.message.LogUtils;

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
     * Detects whether the server is a Paper derivative.
     * <p>
     * Detection must not rely on Paper internals such as
     * {@code com.destroystokyo.paper.PaperConfig} or {@code io.papermc.paper.configuration.Configuration}:
     * upstream removes those classes without notice, and a removal would misreport the server as
     * Spigot and route it into the versioned package-name branch of NMSUtils, which then crashes.
     * <p>
     * The primary probe is the stable Paper API surface: {@code Bukkit.getTPS()}, absent from
     * Spigot/CraftBukkit. The internal class probes remain only as a fallback.
     */
    private static boolean detectPaper() {
        try {
            org.bukkit.Bukkit.class.getMethod("getTPS");
            return true;
        } catch (Throwable ignored) {
            // Not Paper via the API probe; fall through to the class probes.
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
     * Invokes {@code Entity#teleportAsync(Location)}. The method exists on Paper 1.15+ only, so it
     * must be reached through reflection; a direct call would fail class loading on Spigot/CraftBukkit.
     */
    private static void teleportAsyncSilently(Entity entity, Location location) {
        try {
            Method method = Entity.class.getMethod("teleportAsync", Location.class);
            method.invoke(entity, location);
        } catch (Throwable ignored) {
            entity.teleport(location);
        }
    }

    public static CompletableFuture<Boolean> teleportAsync(Entity entity, Location location) {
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
            // Fall back to a synchronous teleport.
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
     * Reads the current server TPS.
     * <p>
     * Delegates to PacketEvents' {@link SpigotReflectionUtil#getTPS()}, which already handles both
     * Paper and Spigot/CraftBukkit, so the server type needs no branching here.
     */
    public static double getTPS() {
        return SpigotReflectionUtil.getTPS();
    }

}
