package cn.aeth520.yuki.check.combat.killaura;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;
import org.bukkit.entity.Player;

/**
 * Invalid accel when player attacking.
 */
@CheckData(
        name = "AttackAcceleration",
        type = CheckType.KILLAURA,
        configName = "AttackAcceleration",
        description = "Invalid accel when player attacking",
        decay = 0.010
)
public final class AttackAcceleration extends Check implements PacketCheck {
    public AttackAcceleration(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            WrapperPlayClientPlayerFlying flying = new WrapperPlayClientPlayerFlying(event);

            if (flying.hasPositionChanged() && player.lastAttack < 3) {
                double acceleration = player.acceleration;
                double deltaXZ = player.deltaXZ;

                float deltaYaw = Math.abs(player.yaw - player.lastYaw);
                float deltaPitch = Math.abs(player.pitch - player.lastPitch);

                boolean shouldExempt = !isExempt(ExemptType.CLIENT_ANTICHEAT);
                boolean validTarget = player.getTarget() != null && player.getTarget() instanceof Player;
                boolean invalid = acceleration < 0.001
                        && deltaYaw > 10.0f
                        && deltaPitch > 26.5
                        && shouldExempt
                        && validTarget
                        && deltaXZ > 0.0;

                if (invalid && reportViolation("accel= " + acceleration
                        + "\ndp= " + deltaPitch
                        + "\ndy= " + deltaYaw
                        + "\npitch= " + deltaYaw)) {
                    event.setCancelled(true);
                    player.onPacketCancel();
                    applySetbackIfOverThreshold();
                }
            }
        } else {
            decayViolations();
        }
    }
}
