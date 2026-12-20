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
        name = "PingKeepAliveId",
        type = CheckType.PINGSPOOF,
        configName = "PingKeepAliveId",
        description = "Invalid KeepAlive"
)
public final class PingKeepAliveId extends Check implements PacketCheck {
    long lastId = -1;

    public PingKeepAliveId(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.KEEP_ALIVE) {
            WrapperPlayClientKeepAlive keepAlive = new WrapperPlayClientKeepAlive(event);

            long id = keepAlive.getId();

            if (id == lastId || id == 0L) {
                if (reportViolation("ID= " + keepAlive.getId()) && shouldModifyPackets()) {
                    applySetbackIfOverThreshold();
                    player.onPacketCancel();
                    event.setCancelled(true);
                    kickPlayer();
                }
            }
        }
    }
}
