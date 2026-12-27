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

    @Nullable
    public PlayerSession getPlayer(@NotNull OfflinePlayer player) {
        // 没有会话就返回 null。这里绝不能 new PlayerSession：若调用方在主线程
        // （例如 /yuki control 查一个被豁免、未注册会话的目标），构造函数里的
        // Penalties.reload() 会同步触发 CheckToggleEvent，随后被异步事件守卫拒绝；
        // 而这个临时对象也不是 sessionMap 里的值，查不到任何真实会话。
        return sessionMap.get(player.getUniqueId());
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
                Yuki.getInstance().getPacketEngine().getServerVersion().toClientVersion(),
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

        PluginLoader.INSTANCE.getSpectateSessions().onQuit(uuid);

        RotationDerivativeFlow.DEBUG_PLAYERS.remove(user.getName());
    }
}
