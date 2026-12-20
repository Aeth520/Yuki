package cn.aeth520.yuki.check.player.packet;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType.Play.Client;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientEntityAction.Action;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientEntityAction;

/**
 * Spoofed Jump Boost.
 */
@CheckData(
        name = "PacketJumpBoost",
        type = CheckType.BADPACKETS,
        description = "Spoofed Jump Boost",
        decay = 0.45
)
public final class PacketJumpBoost extends Check implements PacketCheck {
    public PacketJumpBoost(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == Client.ENTITY_ACTION) {
            WrapperPlayClientEntityAction wrapper = new WrapperPlayClientEntityAction(event);

            if (wrapper.getJumpBoost() < 0
                    && player.clientEntities.getSelf().getRiding().getType() == EntityTypes.CAMEL) return;

            if (isExempt(ExemptType.JOIN)) return;

            if (player.getSetbackTeleportUtil().insideUnloadedChunk()) return;

            if (Math.abs(wrapper.getJumpBoost()) > 100
                    || wrapper.getEntityId() != player.entityID
                    || wrapper.getAction() != Action.START_JUMPING_WITH_HORSE && wrapper.getJumpBoost() != 0) {
                if (wrapper.getJumpBoost() != 0) {
                    if (reportViolation("b= " + wrapper.getJumpBoost()
                            + "\na= " + wrapper.getAction()
                            + "\ne= " + wrapper.getEntityId()) && shouldModifyPackets()) {
                        event.setCancelled(true);
                        player.onPacketCancel();
                    }
                } else {
                    decayViolations();
                }
            }
        }
    }
}
