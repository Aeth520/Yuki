package cn.aeth520.yuki.pipeline.packets.abstracts;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.event.UserDisconnectEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.User;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Getter
public abstract class AbstractPacketListener extends PacketListenerAbstract {
    private final PacketListenerPriority priority;
    private final Map<UUID, PlayerSession> sessionMap = new ConcurrentHashMap<>();

    public AbstractPacketListener(@NotNull PacketListenerPriority priority) {
        this.priority = priority;
    }

    public AbstractPacketListener() {
        this.priority = PacketListenerPriority.NORMAL;
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() == PacketType.Login.Server.LOGIN_SUCCESS) {
            Bukkit.getScheduler().runTaskLaterAsynchronously(Yuki.getInstance(), () -> {
                User user = event.getUser();
                PlayerSession data = PluginLoader.INSTANCE.getSessionRegistry().getPlayer(user);
                if (data == null) {
                    return;
                }
                if (!PluginLoader.INSTANCE.getSessionRegistry().shouldCheck(user)) {
                    return;
                }
                if (sessionMap.containsKey(user.getUUID())) {
                    return;
                }
                sessionMap.putIfAbsent(user.getUUID(), data);
            }, 10L);
        }
    }

    @Override
    public void onUserDisconnect(UserDisconnectEvent event) {
        User user = event.getUser();
        if (user == null) {
            return;
        }
        UUID uuid = user.getUUID();
        if (uuid == null) {
            return;
        }
        sessionMap.remove(uuid);
    }

    protected PlayerSession getData(User user) {
        return sessionMap.get(user.getUUID()) == null ? PluginLoader.INSTANCE.getSessionRegistry().getPlayer(user) : sessionMap.get(user.getUUID());
    }
}
