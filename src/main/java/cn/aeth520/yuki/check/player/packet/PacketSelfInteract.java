package cn.aeth520.yuki.check.player.packet;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;

/**
 * Interacted with self.
 */
@CheckData(
        name = "PacketSelfInteract",
        type = CheckType.BADPACKETS,
        configName = "PacketSelfInteract",
        description = "Interacted with self",
        decay = 1.0,
        setback = 5
)
public final class PacketSelfInteract extends Check implements PacketCheck {
    public PacketSelfInteract(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity packet = new WrapperPlayClientInteractEntity(event);

            if (packet.getEntityId() == player.entityID || packet.getEntityId() < 0) {
                if (buffer++ > 3) {
                    if (reportViolation("e= " + packet.getEntityId()) && shouldModifyPackets()) {
                        player.getSetbackTeleportUtil().executeNonSimulatingSetback();
                        player.mitigateDamage();
                        event.setCancelled(true);
                        player.onPacketCancel();
                        buffer = 0;
                    }
                }
            } else {
                decayBufferOrViolations();
            }
        }
    }
}
