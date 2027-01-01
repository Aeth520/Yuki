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
    private int lastEntity;
    private boolean lastSneaking;
    private boolean hasInteracted;
    // 攻击包不携带潜行状态，只有交互包明确携带时才更新它
    private boolean hasInteractedWithSneak;

    public MultiActionAttackInteract(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())
                || event.getPacketType() == PacketType.Play.Client.CLIENT_TICK_END) {
            hasInteracted = false;
            hasInteractedWithSneak = false;
            return;
        }

        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);
            Boolean sneaking = wrapper.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK
                    ? null
                    : wrapper.isSneaking().orElse(null);
            onInteract(wrapper.getEntityId(), sneaking);
        }
    }

    private void onInteract(int entity, Boolean sneaking) {
        boolean isSneaking = hasInteractedWithSneak && sneaking != null ? sneaking : lastSneaking;

        if (hasInteracted && (entity != lastEntity || isSneaking != lastSneaking)) {
            reportViolation("lastEntity=" + lastEntity + ", entity=" + entity
                    + ", lastSneaking=" + lastSneaking + ", sneaking=" + isSneaking);
        }

        lastEntity = entity;
        if (sneaking != null) {
            lastSneaking = sneaking;
            hasInteractedWithSneak = true;
        }
        hasInteracted = true;
    }
}
