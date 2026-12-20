package cn.aeth520.yuki.pipeline.bukkit.abstracts;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.player.PlayerSession;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public abstract class SessionEventBridge implements Listener {
    private final Map<UUID, PlayerSession> sessionMap = new ConcurrentHashMap<>();

    @EventHandler
    public void handlePlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLaterAsynchronously(Yuki.getInstance(), () -> {
            PlayerSession data = PluginLoader.INSTANCE.getSessionRegistry().getPlayer(player);
            if (data == null) {
                return;
            }
            if (!PluginLoader.INSTANCE.getSessionRegistry().shouldCheck(data.getUser())) {
                return;
            }
            if (sessionMap.containsKey(player.getUniqueId())) {
                return;
            }
            sessionMap.putIfAbsent(player.getUniqueId(), data);
        }, 20L);
    }

    protected PlayerSession getData(Player player) {
        return sessionMap.get(player.getUniqueId());
    }

    protected PlayerSession getData(UUID uuid) {
        return sessionMap.get(uuid);
    }

    @EventHandler
    public void handlePlayerQuit(PlayerQuitEvent event) {
        sessionMap.remove(event.getPlayer().getUniqueId());
    }
}
