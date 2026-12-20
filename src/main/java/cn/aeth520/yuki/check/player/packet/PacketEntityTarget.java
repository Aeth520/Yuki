package cn.aeth520.yuki.check.player.packet;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.entity.TrackedEntity;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;

/**
 * Attack target that the client never received.
 */
@CheckData(
        name = "PacketEntityTarget",
        type = CheckType.BADPACKETS,
        configName = "PacketEntityTarget",
        description = "Attack target that the client never received"
)
public final class PacketEntityTarget extends Check implements PacketCheck {
    final double legacyExpansion = player.getClientVersion().isOlderThan(ClientVersion.V_1_9) ? 0.1 : 0;
    final double maxXZ = 0.3001 + legacyExpansion;
    final double minY = -0.0001 - legacyExpansion;
    final double maxY = 1.8001 + legacyExpansion;

    public PacketEntityTarget(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (!event.getPacketType().equals(PacketType.Play.Client.INTERACT_ENTITY)) return;

        WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);

        if (wrapper.getTarget().isEmpty()) return;

        Vector3f targetVector = wrapper.getTarget().get();

        TrackedEntity packetEntity = player.clientEntities.getEntity(wrapper.getEntityId());

        if (packetEntity == null) return;

        if (!EntityTypes.PLAYER.equals(packetEntity.getType())) {
            return;
        }

        if (isExempt(ExemptType.CLIENT_ANTICHEAT)) return;

        final float scale = (float) packetEntity.getAttributeValue(Attributes.SCALE);

        if (targetVector.y > (minY * scale) && targetVector.y < (maxY * scale)
                && Math.abs(targetVector.x) < (maxXZ * scale)
                && Math.abs(targetVector.z) < (maxXZ * scale)) {
            return;
        }

        String verbose = String.format("x= %.5f\ny= %.5f\nz= %.5f", targetVector.x, targetVector.y, targetVector.z);

        if (reportViolation(verbose)) {
            event.setCancelled(true);
            player.onPacketCancel();
            player.mitigateDamage();
        }
    }
}
