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
 * Attack + Interact same tick.
 */
@CheckData(
        name = "MultiActionAttackInteract",
        type = CheckType.MULTIACTIONS,
        configName = "MultiActionAttackInteract",
        description = "Attack + Interact same tick"
)
public final class MultiActionAttackInteract extends Check implements PacketCheck {
    private long tickCount = 0;
    private long lastAttackTick = -1;
    private long lastInteractTick = -1;

    public MultiActionAttackInteract(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            tickCount++;
            return;
        }

        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            // Attacking an entity makes the client send INTERACT_ENTITY(ATTACK) and ANIMATION (arm swing)
            // together, so attack and interaction must be told apart inside INTERACT_ENTITY by action;
            // ANIMATION cannot be used to detect an attack.
            WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);
            if (wrapper.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                if (lastInteractTick == tickCount) {
                    reportViolation("attack+interact");
                }
                lastAttackTick = tickCount;
            } else {
                // INTERACT / INTERACT_AT = right-click interaction with an entity
                if (lastAttackTick == tickCount) {
                    reportViolation("attack+interact");
                }
                lastInteractTick = tickCount;
            }
        }
    }
}
