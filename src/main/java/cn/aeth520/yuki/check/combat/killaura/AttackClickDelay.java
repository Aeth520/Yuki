package cn.aeth520.yuki.check.combat.killaura;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.entity.TrackedEntity;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;

/**
 * Sprinting attack but clickdelay low.
 */
@CheckData(
        name = "AttackClickDelay",
        type = CheckType.KILLAURA,
        configName = "AttackClickDelay",
        description = "Sprinting attack but clickdelay low",
        decay = 0.55
)
public final class AttackClickDelay extends Check implements PacketCheck {
    public AttackClickDelay(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.PLAYER_POSITION_AND_ROTATION) {
            if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9)) {
                return;
            }
            boolean sprinting = player.isSprinting();
            double deltaXZ = player.getDeltaXZ();
            double acceleration = player.getAcceleration();
            long clickDelay = player.getClickProcessor().getDelay();
            final TrackedEntity target = player.getTarget();

            if (target == null) {
                return;
            }

            boolean invalid = acceleration < 0.0025
                    && deltaXZ > 0.22
                    && sprinting
                    && clickDelay < 250L
                    && player.hasAttackedSince(60L)
                    && target.getType() == EntityTypes.PLAYER;

            if (invalid) {
                if (buffer++ > 6) {
                    if (reportViolation("acceleration= " + acceleration + "\nclickDelay= " + clickDelay + "\ndeltaXZ= " + deltaXZ)) {
                        player.mitigateDamage();
                        buffer = 0;
                    }
                }
            }
        } else {
            decayBufferOrViolations();
        }
    }
}
