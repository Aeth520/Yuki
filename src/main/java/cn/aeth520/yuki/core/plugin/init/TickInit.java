package cn.aeth520.yuki.core.plugin.init;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.core.plugin.interfaces.Init;
import cn.aeth520.yuki.runtime.PerformanceMonitor;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.PaperSupport;
import cn.aeth520.yuki.util.lists.HookedListWrapper;
import cn.aeth520.yuki.util.message.Logs;

import com.github.retrooper.packetevents.util.reflection.Reflection;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import org.bukkit.Bukkit;
import org.bukkit.event.Listener;
import sun.misc.Unsafe;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;
import java.util.logging.Level;

@SuppressWarnings(value = {"unchecked", "deprecated"})
public final class TickInit implements Init, Listener {
    public TickInit() {
    }

    private void tickRelMove() {
        if (Yuki.getInstance() == null || PluginLoader.INSTANCE.isDisable()) {
            return;
        }

        Bukkit.getScheduler().runTaskAsynchronously(Yuki.getInstance(), () -> {
            long startNanos = System.nanoTime();
            for (PlayerSession player : PluginLoader.INSTANCE.getSessionRegistry().getEntries()) {
                if (!player.bypass) {
                    player.checkIndex.getEntityReplication().onEndOfTickEvent();
                }
            }
            PerformanceMonitor.getInstance().recordTickTime(System.nanoTime() - startNanos);
        });
    }

    @Override
    public void init() {
        if (!PluginLoader.INSTANCE.getPluginSettings().getConfig().getBooleanElse("function.sender.post", false)) {
            return;
        }

        boolean useUnsafe = PluginLoader.INSTANCE.getPluginSettings().getConfig().getBoolean("function.sender.unsafe");

        if (!hookTickList(useUnsafe) && !PaperSupport.registerTickEndEvent(this, this::tickAllPlayers)) {
            logUnsupportedCoreError();
        }

        Logs.consolePrefixed("&a✦ TickManager has found its heartbeat.");
        Logs.consolePrefixed("&a✦ AntiCheat is wide awake.");
    }

    private void onEndOfTick(PlayerSession player) {
        player.checkIndex.getEntityReplication().onEndOfTickEvent();
    }

    private void tickAllPlayers() {
        Bukkit.getScheduler().runTaskAsynchronously(Yuki.getInstance(),
                () -> {
                    long startNanos = System.nanoTime();
                    for (PlayerSession player : PluginLoader.INSTANCE.getSessionRegistry().getEntries()) {
                        if (player.bypass) continue;
                        onEndOfTick(player);
                    }
                    PerformanceMonitor.getInstance().recordTickTime(System.nanoTime() - startNanos);
                });
    }

    private boolean hookTickList(boolean useUnsafe) {
        try {
            Object connection = SpigotReflectionUtil.getMinecraftServerConnectionInstance();
            if (connection == null) return false;

            Field connectionsListField = Reflection.getField(connection.getClass(), List.class, 1);
            connectionsListField.setAccessible(true);
            List<Object> originalList = (List<Object>) connectionsListField.get(connection);

            List<Object> hookedList = Collections.synchronizedList(new HookedListWrapper<>(originalList) {
                @Override
                public void onIterator() {
                    tickRelMove();
                }
            });

            if (useUnsafe) {
                Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
                unsafeField.setAccessible(true);
                Unsafe unsafe = (Unsafe) unsafeField.get(null);
                unsafe.putObject(connection, unsafe.objectFieldOffset(connectionsListField), hookedList);
            } else {
                connectionsListField.set(connection, hookedList);
            }
            return true;
        } catch (ReflectiveOperationException e) {
            Yuki.getInstance().getLogger().log(Level.SEVERE, "Failed to hook tick list", e);
            return false;
        }
    }

    private void logUnsupportedCoreError() {
        for (int i = 0; i < 4; i++) {
            Logs.consolePrefixed("&c检测到不支持的服务器核心！");
        }
    }
}
