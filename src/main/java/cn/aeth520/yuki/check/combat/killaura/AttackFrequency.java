package cn.aeth520.yuki.check.combat.killaura;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;

/**
 * Attack frequency.
 */
@CheckData(
        name = "AttackFrequency",
        type = CheckType.KILLAURA,
        configName = "AttackFrequency",
        description = "Attack frequency.",
        decay = 0.8,
        experimental = true
)
public final class AttackFrequency extends Check implements PacketCheck {
    private int movements;
    private int lastMovements;
    private int total;
    private int invalid;

    public AttackFrequency(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            final WrapperPlayClientInteractEntity interact = new WrapperPlayClientInteractEntity(event);
            if (interact.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                final double cps = player.getCps();
                final boolean proper = cps > 7.2 && movements < 4 && lastMovements < 4 && !isExempt(ExemptType.CLIENT_ANTICHEAT);
                if (proper) {
                    final boolean flag = movements == lastMovements && shouldModifyPackets();
                    if (flag) {
                        ++invalid;
                    }
                    if (++total == 30) {
                        if (invalid > 28) {
                            if (buffer++ > 6) {
                                if (reportViolation("invalid= " + invalid + "\ncps= " + cps)) {
                                    player.mitigateDamage();
                                }
                            }
                        } else {
                            decayBufferOrViolations();
                        }
                        invalid = 0;
                        total = 0;
                    }
                }
                lastMovements = movements;
                movements = 0;
            }
        } else if (isFlying(event.getPacketType())) {
            ++movements;
        }
    }
}
