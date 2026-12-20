package cn.aeth520.yuki.check.player.impossible;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.GameMode;

/**
 * Spectate Disabler.
 */
@CheckData(
        name = "ImpossibleSpectate",
        type = CheckType.IMPOSSIBLE,
        configName = "ImpossibleSpectate",
        description = "Spectate Disabler"
)
public final class ImpossibleSpectate extends Check implements PacketCheck {
    public ImpossibleSpectate(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.SPECTATE) {
            if (player.gamemode != GameMode.SPECTATOR && player.gamemode != null) {
                if (reportViolation()) {
                    event.setCancelled(true);
                    player.onPacketCancel();
                }
            }
        }
    }
}
