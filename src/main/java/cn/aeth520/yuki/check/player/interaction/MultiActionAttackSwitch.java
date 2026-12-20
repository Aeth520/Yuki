package cn.aeth520.yuki.check.player.interaction;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

/**
 * Attack + Switch same tick.
 */
@CheckData(
        name = "MultiActionAttackSwitch",
        type = CheckType.MULTIACTIONS,
        configName = "MultiActionAttackSwitch",
        description = "Attack + Switch same tick"
)
public final class MultiActionAttackSwitch extends Check implements PacketCheck {
    private long tickCount = 0;
    private long lastAttackTick = -1;
    private long lastSwitchTick = -1;

    public MultiActionAttackSwitch(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            tickCount++;
            return;
        }

        // Only a real entity attack (INTERACT_ENTITY with the ATTACK action) counts as an
        // attack. The arm-swing animation (ANIMATION) is also sent alongside item use such as
        // throwing a snowball, so it cannot be used as attack evidence
        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);
            if (wrapper.getAction() != WrapperPlayClientInteractEntity.InteractAction.ATTACK) return;

            if (lastSwitchTick == tickCount) {
                reportViolation("attack+switch");
            }
            lastAttackTick = tickCount;
        } else if (event.getPacketType() == PacketType.Play.Client.HELD_ITEM_CHANGE) {
            if (lastAttackTick == tickCount) {
                reportViolation("attack+switch");
            }
            lastSwitchTick = tickCount;
        }
    }
}
