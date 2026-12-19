package cn.aeth520.yuki.check.combat.autoblock;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerData;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;

/**
 * Interact when Blocking.
 */
@CheckData(
        name = "BlockInteractWhileUse",
        type = CheckType.AUTOBLOCK,
        configName = "BlockInteractWhileUse",
        description = "Interact when Blocking",
        setback = 3
)
public final class BlockInteractWhileUse extends Check implements PacketCheck {
    int lastInteractEntity;

    public BlockInteractWhileUse(PlayerData player) {
        super(player);
        lastInteractEntity = -1;
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType().equals(PacketType.Play.Client.INTERACT_ENTITY)) {
            if (isExempt(ExemptType.CLIENT_ANTICHEAT, ExemptType.CLIENT_VERSION) || player.isCouldSkipTick()) return;

            WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);
            if (wrapper.getAction().equals(WrapperPlayClientInteractEntity.InteractAction.INTERACT)) {
                lastInteractEntity = wrapper.getEntityId();
            }

            if (wrapper.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                if (player.packetStateData.isSlowedByUsingItem()
                        && player.packetStateData.lastSlotSelected
                        == player.packetStateData.getSlowedByUsingItemSlot()) {
                    if (wrapper.getEntityId() != lastInteractEntity) {
                        if (buffer++ > 4) {
                            if (reportViolation()) {
                                resetPlayerUseItem(player.bukkitPlayer);
                                player.onPacketCancel();
                                player.mitigateDamage();
                            }
                        }
                    }
                } else {
                    decayBufferOrViolations();
                }
            }
            lastInteractEntity = -1;
        }
    }
}
