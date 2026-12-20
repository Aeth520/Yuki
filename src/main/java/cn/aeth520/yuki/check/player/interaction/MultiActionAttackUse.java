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
 * Attack + Use same tick.
 */
@CheckData(
        name = "MultiActionAttackUse",
        type = CheckType.MULTIACTIONS,
        configName = "MultiActionAttackUse",
        description = "Attack + Use same tick"
)
public final class MultiActionAttackUse extends Check implements PacketCheck {
    private long tickCount = 0;
    private long lastAttackTick = -1;
    private long lastUseTick = -1;

    public MultiActionAttackUse(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            tickCount++;
            return;
        }

        // Only a real entity attack (INTERACT_ENTITY + ATTACK) counts as an attack.
        // The arm swing (ANIMATION) accompanies item use (such as throwing a snowball) and cannot
        // evidence an attack.
        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);
            if (wrapper.getAction() != WrapperPlayClientInteractEntity.InteractAction.ATTACK) return;

            if (lastUseTick == tickCount) {
                reportViolation("attack+use");
            }
            lastAttackTick = tickCount;
        } else if (event.getPacketType() == PacketType.Play.Client.USE_ITEM) {
            if (lastAttackTick == tickCount) {
                reportViolation("attack+use");
            }
            lastUseTick = tickCount;
        }
    }
}
