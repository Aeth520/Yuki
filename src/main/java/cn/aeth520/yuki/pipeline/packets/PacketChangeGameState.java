package cn.aeth520.yuki.pipeline.packets;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerChangeGameState;

public final class PacketChangeGameState extends Check implements PacketCheck {
    public PacketChangeGameState(PlayerSession playerSession) {
        super(playerSession);
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() == PacketType.Play.Server.CHANGE_GAME_STATE) {
            WrapperPlayServerChangeGameState packet = new WrapperPlayServerChangeGameState(event);

            if (packet.getReason() == WrapperPlayServerChangeGameState.Reason.CHANGE_GAME_MODE) {
                player.sendTransaction();

                player.latencyTransactions.addRealTimeTask(player.lastTransactionSent.get(), () -> {
                    GameMode previous = player.gamemode;
                    int gamemode = (int) packet.getValue();

                    if (gamemode < 0 || gamemode >= GameMode.values().length) {
                        player.gamemode = GameMode.SURVIVAL;
                    } else {
                        player.gamemode = GameMode.values()[gamemode];
                    }

                    if (previous == GameMode.SPECTATOR && player.gamemode != GameMode.SPECTATOR) {
                        PluginLoader.INSTANCE.getSpectateSessions().spectatingPlayers.containsKey(player.uuid);
                    }
                });
            }
        }
    }
}
