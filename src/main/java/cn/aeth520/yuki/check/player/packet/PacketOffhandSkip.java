package cn.aeth520.yuki.check.player.packet;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;

/**
 * Offhand action sent without the main-hand counterpart.
 */
@CheckData(
        name = "PacketOffhandSkip",
        type = CheckType.BADPACKETS,
        configName = "PacketOffhandSkip",
        description = "Offhand action sent without the main-hand counterpart",
        decay = 0.56
)
public final class PacketOffhandSkip extends Check implements PostPredictionCheck {
    private boolean sentMainHand;
    private int requiredEntity;
    private boolean requiredSneaking;

    public PacketOffhandSkip(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9)) {
            final WrapperPlayClientInteractEntity packet = new WrapperPlayClientInteractEntity(event);
            WrapperPlayClientInteractEntity.InteractAction action = packet.getAction();
            if (action != WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                final boolean sneaking = packet.isSneaking().orElse(false);
                final int entity = packet.getEntityId();

                if (packet.getHand() == InteractionHand.OFF_HAND) {
                    if (action == WrapperPlayClientInteractEntity.InteractAction.INTERACT) {
                        if (!sentMainHand) {
                            if (reportViolation("Skipped Mainhand") && shouldModifyPackets()) {
                                event.setCancelled(true);
                                player.onPacketCancel();
                            }
                        }
                        sentMainHand = false;
                    } else if (sneaking != requiredSneaking || entity != requiredEntity) {
                        String verbose = "requiredEntity=" + requiredEntity + "\nentity=" + entity
                                + "\nrequiredSneaking=" + requiredSneaking + "\nsneaking=" + sneaking;
                        if (reportViolation(verbose) && shouldModifyPackets()) {
                            event.setCancelled(true);
                            player.onPacketCancel();
                            decayBufferOrViolations();
                        }
                    }
                } else {
                    requiredEntity = entity;
                    requiredSneaking = sneaking;
                    sentMainHand = true;
                    decayBufferOrViolations();
                }
            }
        }

        if (isTickPacket(event.getPacketType())) {
            sentMainHand = false;
        }
    }
}
