package cn.aeth520.yuki.check.player.ping;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientKeepAlive;

/**
 * Invalid KeepAlive.
 */
@CheckData(
        name = "PingKeepAliveDuplicate",
        type = CheckType.PINGSPOOF,
        configName = "PingKeepAliveDuplicate",
        description = "Invalid KeepAlive",
        decay = 0.26,
        setback = 1
)
public final class PingKeepAliveDuplicate extends Check implements PacketCheck {
    public PingKeepAliveDuplicate(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.KEEP_ALIVE) {
            WrapperPlayClientKeepAlive keepAlive = new WrapperPlayClientKeepAlive(event);

            if (keepAlive.getId() == 10000) {
                if (reportViolation()) {
                    applySetbackIfOverThreshold();
                    player.onPacketCancel();
                    event.setCancelled(true);
                    kickPlayer();
                }
            } else {
                decayBufferOrViolations();
            }
        }
    }
}
