package cn.aeth520.yuki.pipeline.packets;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.check.combat.rotation.RotationDerivativeFlow;
import cn.aeth520.yuki.core.plugin.hooks.ViaPipelineEnforcer;
import cn.aeth520.yuki.runtime.SessionRegistry;
import cn.aeth520.yuki.pipeline.packets.abstracts.AbstractPacketListener;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.message.LogUtils;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.event.UserConnectEvent;
import com.github.retrooper.packetevents.event.UserDisconnectEvent;
import com.github.retrooper.packetevents.protocol.ConnectionState;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.User;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class PacketPlayerJoinQuit extends AbstractPacketListener {

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() == PacketType.Login.Server.LOGIN_SUCCESS) {
            User user = event.getUser();
            LogUtils.consolePrefixed("&aRegistering user &b" + user.getName() +
                    " &7(" + user.getClientVersion().getReleaseName() + ") &awith uuid " + user.getUUID());
            event.getTasksAfterSend().add(() -> PluginLoader.INSTANCE.getSessionRegistry().addUser(user));
            Bukkit.getScheduler().runTaskLaterAsynchronously(Yuki.getInstance(), () -> {
                PlayerSession data = PluginLoader.INSTANCE.getSessionRegistry().getPlayer(user);
                if (data != null) {
                    Player player = event.getPlayer();
                    if (data.gamemode == null) {
                        if (player == null) {
                            data.gamemode = GameMode.SURVIVAL;
                        } else {
                            data.gamemode = SpigotConversionUtil.fromBukkitGameMode(player.getGameMode());
                        }
                    }
                    if (player != null) {
                        ViaPipelineEnforcer.enforce(player);
                    }
                }
            }, 10L);

        }
    }

    @Override
    public void onUserConnect(UserConnectEvent event) {
        if (event.getUser().getConnectionState() == ConnectionState.PLAY
                && !PluginLoader.INSTANCE.getSessionRegistry().exemptUsers.contains(event.getUser())) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onUserDisconnect(UserDisconnectEvent event) {
        User user = event.getUser();
        Bukkit.getScheduler().runTaskLaterAsynchronously(Yuki.getInstance(), () -> {
            SessionRegistry sessionRegistry = PluginLoader.INSTANCE.getSessionRegistry();
            sessionRegistry.remove(user);

            if (user.getProfile().getUUID() == null) return;

            Player player = Bukkit.getPlayer(user.getProfile().getUUID());
            if (player != null) {
                PluginLoader.INSTANCE.getAlertManager().handlePlayerQuit(player.getUniqueId());
                PluginLoader.INSTANCE.getSpectateManager().onQuit(player.getUniqueId());
                RotationDerivativeFlow.DEBUG_PLAYERS.remove(player.getName());
                LogUtils.consolePrefixed("&fHandling disconnection for " + user.getName());
            }
        }, 5L);
    }
}
