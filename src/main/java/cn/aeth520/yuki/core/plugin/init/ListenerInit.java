package cn.aeth520.yuki.core.plugin.init;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.core.plugin.interfaces.Init;
import cn.aeth520.yuki.pipeline.bukkit.*;
import cn.aeth520.yuki.pipeline.bukkit.hooks.*;
import cn.aeth520.yuki.util.message.LogUtils;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import org.bukkit.Bukkit;
import org.bukkit.event.Listener;

import java.util.Arrays;
import java.util.List;

public final class ListenerInit implements Init {
    private final Yuki plugin = Yuki.getInstance();

    @Override
    public void init() {
        final ServerVersion serverVersion = plugin.getPacketEventsManager().getServerVersion();

        final List<Listener> listeners = Arrays.asList(
                new PlayerAnimationListener(),
                new PlayerCommandListener(),
                new PlayerBlockPlaceListener(),
                new PlayerMovementListener(),
                new PlayerAttackListener(),
                new PlayerJoinQuitListener(),
                new ServerPistonListener(),
                new PlayerChatListener(),
                new PlayerConsumeListener(),
                new PluginDisableListener(),
                new ServerFreezeListener(),
                new GuiListener()
        );

        listeners.forEach(listener -> Bukkit.getPluginManager().registerEvents(listener, Yuki.getInstance()));

        if (serverVersion.isNewerThanOrEquals(ServerVersion.V_1_9)) {
            Bukkit.getPluginManager().registerEvents(new PlayerElytraListener(), plugin);
        }
        // EntityResurrectEvent and the dual-wield equipment API require 1.11+:
        // registering this listener on 1.9/1.10 throws NoClassDefFoundError during class loading.
        if (serverVersion.isNewerThanOrEquals(ServerVersion.V_1_11)) {
            Bukkit.getPluginManager().registerEvents(new PlayerInventoryListener(), plugin);
        }
        if (serverVersion.isNewerThanOrEquals(ServerVersion.V_1_13)) {
            Bukkit.getPluginManager().registerEvents(new PlayerUseTridentListener(), plugin);
        }

        if (HookInit.getMythicMobsHook().isEnabled()) {
            Bukkit.getPluginManager().registerEvents(new MythicMobListener(), plugin);
        }

        if (PluginLoader.INSTANCE.getConfigManager().isHookWorldGuard()) {
            Bukkit.getPluginManager().registerEvents(new WorldGuardListener(), plugin);
            LogUtils.consolePrefixed("&c检查到您开启了World Guard的Hook,这可能会造成一些绕过!");
        }

        LogUtils.consolePrefixed("&aBukkitListener Initialized!");
    }
}
