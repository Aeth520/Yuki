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
 * Multiple attacks same tick.
 */
@CheckData(
        name = "MultiActionMultiAttack",
        type = CheckType.MULTIACTIONS,
        configName = "MultiActionMultiAttack",
        description = "Multiple attacks same tick"
)
public final class MultiActionMultiAttack extends Check implements PacketCheck {
    private long tickCount = 0;
    private long lastAttackTick = -1;
    private double multiAttackBuffer = 0;

    public MultiActionMultiAttack(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            tickCount++;
            return;
        }

        // Only a real entity attack (INTERACT_ENTITY + ATTACK) counts as an attack.
        // The arm swing (ANIMATION) is sent every tick while digging blocks and cannot evidence an attack.
        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);
            if (wrapper.getAction() != WrapperPlayClientInteractEntity.InteractAction.ATTACK) return;

            if (lastAttackTick == tickCount) {
                // An occasional same-tick double click has legitimate causes (a worn mouse switch
                // bouncing 5-30ms, fast manual clicking landing in the same 50ms window).
                // The cheat signature is several attacks per tick sustained over time, so a buffer
                // separates the occasional case from the sustained one.
                if (multiAttackBuffer++ > 4) {
                    reportViolation("multi-attack");
                    multiAttackBuffer = 3;
                }
            } else {
                lastAttackTick = tickCount;
                multiAttackBuffer = Math.max(0, multiAttackBuffer - 0.5);
            }
        }
    }
}
