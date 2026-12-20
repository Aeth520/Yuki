package cn.aeth520.yuki.runtime;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.check.combat.rotation.RotationDerivativeFlow;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.netty.channel.ChannelHelper;
import com.github.retrooper.packetevents.protocol.ConnectionState;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import io.netty.channel.Channel;
import lombok.Getter;
import lombok.NonNull;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class SessionRegistry {
    /**
     * Users exempt from checking. Entries are dropped on quit, so a plain concurrent set is enough;
     * this used to be a soft-reference map, which made lookups depend on GC timing.
     */
    public final Set<User> exemptUsers = ConcurrentHashMap.newKeySet();
    @Getter
    private final Map<UUID, PlayerSession> sessionMap = new ConcurrentHashMap<>();

    public PlayerSession getPlayer(@NotNull OfflinePlayer player) {
        if (sessionMap.containsKey(player.getUniqueId())) {
            return sessionMap.get(player.getUniqueId());
        } else {
            return sessionMap.get(new PlayerSession(createUser(player)));
        }
    }

    @Nullable
    public PlayerSession getPlayer(@NonNull UUID uuid) {
        Object channel = PacketEvents.getAPI().getProtocolManager().getChannel(uuid);
        User user = PacketEvents.getAPI().getProtocolManager().getUser(channel);
        return getPlayer(user);
    }

    public boolean shouldCheck(@NotNull User user) {
        if (exemptUsers.contains(user) || !ChannelHelper.isOpen(user.getChannel())) {
            return false;
        }

        if (user.getUUID() != null) {
            Player player = Bukkit.getPlayer(user.getUUID());
            if (player != null && player.hasPermission("yuki.exempt")) {
                exemptUsers.add(user);
                return false;
            }
        }
        return true;
    }

    @Nullable
    public PlayerSession getPlayer(@NotNull User user) {
        return user.getUUID() != null ? sessionMap.get(user.getUUID()) : null;
    }

    public void addUser(@NotNull User user) {
        if (shouldCheck(user)) {
            if (exemptUsers.contains(user)) {
                return;
            }
            sessionMap.put(user.getUUID(), new PlayerSession(user));
        }
    }

    public void remove(@Nullable User user) {
        if (user != null && user.getUUID() != null) {
            sessionMap.remove(user.getUUID());
        }
    }

    public Collection<PlayerSession> getEntries() {
        return sessionMap.values();
    }

    public int size() {
        return sessionMap.size();
    }

    public User createUser(@NotNull OfflinePlayer player) {
        final Channel channel = (Channel) PacketEvents.getAPI().getPlayerManager().getChannel(player);
        return new User(
                channel,
                ConnectionState.PLAY,
                Yuki.getInstance().getPacketEventsManager().getServerVersion().toClientVersion(),
                new UserProfile(player.getUniqueId(), player.getName())
        );
    }

    public void onDisconnect(User user) {
        exemptUsers.remove(user);
        remove(user);

        UUID uuid = user.getProfile().getUUID();

        if (uuid == null)
            return;

        PluginLoader.INSTANCE.getAlertManager().handlePlayerQuit(
                uuid
        );

        PluginLoader.INSTANCE.getSpectateManager().onQuit(uuid);

        RotationDerivativeFlow.DEBUG_PLAYERS.remove(user.getName());
    }
}
