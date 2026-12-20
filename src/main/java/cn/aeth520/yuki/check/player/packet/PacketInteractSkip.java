package cn.aeth520.yuki.check.player.packet;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.entity.TrackedEntity;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

/**
 * Missed Interact.
 */
@CheckData(
        name = "PacketInteractSkip",
        type = CheckType.BADPACKETS,
        configName = "PacketInteractSkip",
        description = "Missed Interact",
        decay = 0.45
)
public final class PacketInteractSkip extends Check implements PacketCheck {

    private final boolean exempt = player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_7_10) || isExempt(ExemptType.CLIENT_ANTICHEAT);
    private boolean sentInteractAt = false;
    private int requiredEntity;
    private InteractionHand requiredHand;
    private boolean requiredSneaking;

    public PacketInteractSkip(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (exempt) {
            return;
        }

        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            final WrapperPlayClientInteractEntity packet = new WrapperPlayClientInteractEntity(event);

            final TrackedEntity entity = player.clientEntities.entityMap.get(packet.getEntityId());

            if (entity == null) {
                return;
            }

            if (entity.getType() == EntityTypes.ARMOR_STAND) {
                return;
            }

            final boolean sneaking = packet.isSneaking().orElse(false);

            switch (packet.getAction()) {
                case INTERACT -> {
                    if (!sentInteractAt) {
                        if (reportViolation("Skipped Interact-At") && shouldModifyPackets()) {
                            event.setCancelled(true);
                            player.onPacketCancel();
                        }
                    } else if (packet.getEntityId() != requiredEntity || packet.getHand() != requiredHand || sneaking != requiredSneaking) {
                        String verbose = "requiredEntity=" + requiredEntity + "\nentity=" + packet.getEntityId()
                                + "\nrequiredHand=" + requiredHand + "\nhand=" + packet.getHand()
                                + "\nrequiredSneaking=" + requiredSneaking + "\nsneaking=" + sneaking;
                        if (reportViolation(verbose) && shouldModifyPackets()) {
                            event.setCancelled(true);
                            player.onPacketCancel();
                            player.mitigateDamage();
                        }
                    }

                    sentInteractAt = false;
                }
                case INTERACT_AT -> {
                    if (sentInteractAt) {
                        if (reportViolation("missed interact") && shouldModifyPackets()) {
                            event.setCancelled(true);
                            player.onPacketCancel();
                            player.mitigateDamage();
                        }
                    }

                    requiredHand = packet.getHand();
                    requiredEntity = packet.getEntityId();
                    requiredSneaking = sneaking;
                    sentInteractAt = true;
                }
            }
        }

        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            if (sentInteractAt) {
                sentInteractAt = false;
                if (alert("Skipped Ticking??")) {
                    player.mitigateDamage();
                }
            }
        }
    }
}
