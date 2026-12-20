package cn.aeth520.yuki.check.player.interaction;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

/**
 * Attack + Drop same tick.
 */
@CheckData(
        name = "MultiActionAttackDrop",
        type = CheckType.MULTIACTIONS,
        configName = "MultiActionAttackDrop",
        description = "Attack + Drop same tick"
)
public final class MultiActionAttackDrop extends Check implements PacketCheck {
    private long tickCount = 0;
    private long lastAttackTick = -1;
    private long lastDropTick = -1;

    public MultiActionAttackDrop(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            tickCount++;
            return;
        }

        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            // Only a real entity attack (INTERACT_ENTITY + ATTACK) counts as an attack; the arm
            // swing (ANIMATION) also accompanies item use and digging and therefore cannot
            // evidence an attack
            WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);
            if (wrapper.getAction() != WrapperPlayClientInteractEntity.InteractAction.ATTACK) return;

            if (lastDropTick == tickCount) {
                reportViolation("attack+drop");
            }
            lastAttackTick = tickCount;
        } else if (event.getPacketType() == PacketType.Play.Client.PLAYER_DIGGING) {
            DiggingAction action = new WrapperPlayClientPlayerDigging(event).getAction();
            if (action == DiggingAction.DROP_ITEM || action == DiggingAction.DROP_ITEM_STACK) {
                if (lastAttackTick == tickCount) {
                    reportViolation("attack+drop");
                }
                lastDropTick = tickCount;
            }
        }
    }
}
