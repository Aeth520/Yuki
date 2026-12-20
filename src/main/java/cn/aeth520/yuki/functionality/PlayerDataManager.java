package cn.aeth520.yuki.functionality;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.check.combat.rotation.RotationDerivativeFlow;
import cn.aeth520.yuki.player.PlayerData;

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

public final class PlayerDataManager {
    /**
     * Users exempt from checking. Entries are dropped on quit, so a plain concurrent set is enough;
     * this used to be a soft-reference map, which made lookups depend on GC timing.
     */
    public final Set<User> exemptUsers = ConcurrentHashMap.newKeySet();
    @Getter
    private final Map<UUID, PlayerData> playerDataMap = new ConcurrentHashMap<>();

    public PlayerData getPlayer(@NotNull OfflinePlayer player) {
        if (playerDataMap.containsKey(player.getUniqueId())) {
            return playerDataMap.get(player.getUniqueId());
        } else {
            return playerDataMap.get(new PlayerData(createUser(player)));
        }
    }

    @Nullable
    public PlayerData getPlayer(@NonNull UUID uuid) {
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
    public PlayerData getPlayer(@NotNull User user) {
        return user.getUUID() != null ? playerDataMap.get(user.getUUID()) : null;
    }

    public void addUser(@NotNull User user) {
        if (shouldCheck(user)) {
            if (exemptUsers.contains(user)) {
                return;
            }
            playerDataMap.put(user.getUUID(), new PlayerData(user));
        }
    }

    public void remove(@Nullable User user) {
        if (user != null && user.getUUID() != null) {
            playerDataMap.remove(user.getUUID());
        }
    }

    public Collection<PlayerData> getEntries() {
        return playerDataMap.values();
    }

    public int size() {
        return playerDataMap.size();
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
