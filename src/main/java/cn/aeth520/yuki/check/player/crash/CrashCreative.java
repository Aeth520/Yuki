package cn.aeth520.yuki.check.player.crash;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.GameMode;

/**
 * Spoofed Creative Packet.
 */
@CheckData(
        name = "CrashCreative",
        type = CheckType.CRASH,
        configName = "CrashCreative",
        description = "Spoofed Creative Packet"
)
public final class CrashCreative extends Check implements PacketCheck {
    public CrashCreative(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.CREATIVE_INVENTORY_ACTION) {
            if (player.gamemode != GameMode.CREATIVE && player.gamemode != null) {
                if (reportViolation("mode= " + player.gamemode)) {
                    player.getSetbackTeleportUtil().executeViolationSetback();
                    event.setCancelled(true);
                    player.onPacketCancel();
                    kickPlayer();
                }
            }
        }
    }
}
