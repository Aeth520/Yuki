package cn.aeth520.yuki.check.impl.player.impossible;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerData;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.GameMode;

@CheckData(name = "ImpossibleF (SPECTATE)", configName = "ImpossibleF", description = "Spectate Disabler", type = CheckType.IMPOSSIBLE)
public final class ImpossibleF extends Check implements PacketCheck {
    public ImpossibleF(PlayerData player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.SPECTATE) {
            if (player.gamemode != GameMode.SPECTATOR && player.gamemode != null) {
                if (flagAndAlert()) {
                    event.setCancelled(true);
                    player.onPacketCancel();
                }
            }
        }
    }
}
