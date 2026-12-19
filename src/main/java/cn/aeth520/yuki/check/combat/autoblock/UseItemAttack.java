package cn.aeth520.yuki.check.combat.autoblock;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerData;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;

/**
 * When players attack entities while using item.
 */
@CheckData(
        name = "UseItemAttack",
        type = CheckType.AUTOBLOCK,
        configName = "UseItemAttack",
        description = "When players attack entities while using item",
        decay = 0.25
)
public final class UseItemAttack extends Check implements PacketCheck {
    long lastFlag;
    int tick;

    public UseItemAttack(PlayerData player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (player.packetStateData.isSlowedByUsingItem()
                && (player.packetStateData.eatingHand == InteractionHand.OFF_HAND)
                && event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            if (new WrapperPlayClientInteractEntity(event).getAction()
                    == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                if (tick++ > 6) {
                    if (player.packetStateData.lastSlotSelected != player.packetStateData.getSlowedByUsingItemSlot()) {
                        tick = 0;
                        return;
                    }

                    if (time() - lastFlag < 500L || buffer++ < 10) {
                        return;
                    }

                    if (reportViolation("t= " + tick)) {
                        event.setCancelled(true);
                        resetPlayerUseItem(player.bukkitPlayer);
                        player.onPacketCancel();
                        lastFlag = time();
                    }
                }
            } else {
                decayBufferOrViolations();
                tick = 0;
            }
        }
    }
}
