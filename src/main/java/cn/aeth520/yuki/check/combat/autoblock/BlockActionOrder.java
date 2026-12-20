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
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

/**
 * Block Order.
 */
@CheckData(
        name = "BlockActionOrder",
        type = CheckType.AUTOBLOCK,
        configName = "BlockActionOrder",
        description = "Block Order",
        decay = 0.35,
        setback = 6,
        experimental = true
)
public final class BlockActionOrder extends Check implements PostPredictionCheck {
    boolean sentPlacement;

    public BlockActionOrder(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (player.getClientVersion().isNewerThan(ClientVersion.V_1_8) && (!player.skippedTickInActualMovement || !player.isTickingReliablyFor(3))) {
            sentPlacement = false;
        }
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        PacketTypeCommon packetType = event.getPacketType();

        if (WrapperPlayClientPlayerFlying.isFlying(packetType)) {
            sentPlacement = false;
            return;
        }

        if (isExempt(ExemptType.CLIENT_ANTICHEAT)) {
            sentPlacement = false;
            return;
        }

        if (packetType != PacketType.Play.Client.PLAYER_BLOCK_PLACEMENT && packetType != PacketType.Play.Client.PLAYER_DIGGING) {
            return;
        }

        if (packetType == PacketType.Play.Client.PLAYER_BLOCK_PLACEMENT) {
            sentPlacement = true;
        } else if (sentPlacement) {
            DiggingAction action = new WrapperPlayClientPlayerDigging(event).getAction();
            if (action == DiggingAction.DROP_ITEM || action == DiggingAction.DROP_ITEM_STACK) {
                if (isExempt(ExemptType.CLIENT_ANTICHEAT, ExemptType.INVALID_GAMEMODE)) return;
                if (reportViolation()) {
                    event.setCancelled(true);
                    player.onPacketCancel();
                }
            }
        } else {
            decayBufferOrViolations();
        }
    }
}
