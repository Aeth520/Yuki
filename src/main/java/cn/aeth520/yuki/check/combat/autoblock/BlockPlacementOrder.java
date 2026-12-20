package cn.aeth520.yuki.check.combat.autoblock;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;

/**
 * Invalid Placement Order.
 */
@CheckData(
        name = "BlockPlacementOrder",
        type = CheckType.AUTOBLOCK,
        configName = "BlockPlacementOrder",
        description = "Invalid Placement Order",
        decay = 0.35,
        setback = 7,
        experimental = true
)
public final class BlockPlacementOrder extends Check implements PostPredictionCheck {
    boolean sentPlacement;

    public BlockPlacementOrder(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (predictionComplete.isChecked()) {
            if (!player.isCouldSkipTick()) {
                sentPlacement = false;
            }
        }
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        PacketTypeCommon packetType = event.getPacketType();

        if (isTickPacket(packetType)) {
            sentPlacement = false;
            return;
        }

        if (isExempt(ExemptType.CLIENT_ANTICHEAT)) {
            sentPlacement = false;
            return;
        }

        if (packetType == PacketType.Play.Client.PLAYER_BLOCK_PLACEMENT) {
            sentPlacement = true;
        } else if (packetType == PacketType.Play.Client.INTERACT_ENTITY) {
            if (isExempt(ExemptType.CLIENT_ANTICHEAT, ExemptType.INVALID_GAMEMODE)) return;
            WrapperPlayClientInteractEntity interact = new WrapperPlayClientInteractEntity(event);
            if (interact.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                if (sentPlacement) {
                    if (buffer++ > 3.5) {
                        if (reportViolation()) {
                            event.setCancelled(true);
                            player.onPacketCancel();
                            buffer = 0.0;
                        }
                    }
                }
            } else {
                decayBufferOrViolations();
            }
        }
    }
}
