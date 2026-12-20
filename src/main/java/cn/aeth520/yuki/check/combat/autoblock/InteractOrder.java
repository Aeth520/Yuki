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
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;

/**
 * Invalid interact order.
 */
@CheckData(
        name = "InteractOrder",
        type = CheckType.AUTOBLOCK,
        configName = "InteractOrder",
        description = "Invalid interact order",
        decay = 0.64,
        experimental = true
)
public final class InteractOrder extends Check implements PostPredictionCheck {
    private int invalid;
    private boolean interact;
    private boolean attack;

    public InteractOrder(PlayerSession player) {
        super(player);
        attack = false;
        interact = false;
        invalid = 0;
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            if (isExempt(ExemptType.CLIENT_ANTICHEAT, ExemptType.INVALID_GAMEMODE)) return;
            if (new WrapperPlayClientInteractEntity(event).getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                attack = true;
            } else {
                interact = true;
            }
        }

        if (event.getPacketType() == PacketType.Play.Client.PLAYER_BLOCK_PLACEMENT || event.getPacketType() == PacketType.Play.Client.USE_ITEM) {
            if (attack && !interact) {
                if (!player.canSkipTicks()) {
                    if (reportViolation()) {
                        event.setCancelled(true);
                        player.onPacketCancel();
                        if (isOverSetbackThreshold()) resetPlayerUseItem(player.bukkitPlayer);
                    }
                } else {
                    invalid++;
                }
            } else {
                decayBufferOrViolations();
            }
        }

        if (isTickPacket(event.getPacketType()) && !player.isCouldSkipTick()) {
            interact = attack = false;
            decayViolations();
        }
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (!player.isCouldSkipTick()) return;

        if (player.isTickingReliablyFor(3)) {
            if (buffer++ > 4) {
                for (; invalid >= 1; invalid--) {
                    if (reportViolation()) {
                        player.mitigateDamage();
                    }
                }
            }
        }

        invalid = 0;
        interact = attack = false;
        decayViolations();
    }
}
