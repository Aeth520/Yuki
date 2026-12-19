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
 * MultiAction when UseItem.
 */
@CheckData(
        name = "UseItemMultiAction",
        type = CheckType.AUTOBLOCK,
        configName = "UseItemMultiAction",
        description = "MultiAction when UseItem",
        setback = 5
)
public final class UseItemMultiAction extends Check implements PacketCheck {
    long lastUseItem;
    long useItem;

    public UseItemMultiAction(PlayerData player) {
        super(player);
        useItem = -1L;
        lastUseItem = -1L;
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType().equals(PacketType.Play.Client.INTERACT_ENTITY)) {
            WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);

            if (isExempt(ExemptType.CLIENT_VERSION)) {
                return;
            }

            if (wrapper.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                if (player.packetStateData.isSlowedByUsingItem()
                        && player.packetStateData.lastSlotSelected
                        == player.packetStateData.getSlowedByUsingItemSlot()) {
                    if (lastUseItem == -1L && useItem == -1L) {
                        useItem = player.lastBlockPlaceUseItem;
                        lastUseItem = useItem;
                        return;
                    }

                    if (useItem == lastUseItem) {
                        if (buffer++ > 3) {
                            if (reportViolation("now= " + useItem + "\nlast= " + lastUseItem)) {
                                applySetbackIfOverThreshold();
                                resetPlayerUseItem(player.bukkitPlayer);
                                player.onPacketCancel();
                                player.mitigateDamage();
                                buffer = 0;
                            }
                        }
                    } else {
                        decayBufferOrViolations();
                    }
                }

                lastUseItem = useItem;
                useItem = player.lastBlockPlaceUseItem;
            }
        }
    }
}
