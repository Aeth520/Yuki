package cn.aeth520.yuki.check.player.packet;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;

/**
 * Check for y onsistent.
 */
@CheckData(
        name = "PacketVerticalDrift",
        type = CheckType.BADPACKETS,
        configName = "PacketVerticalDrift",
        description = "Check for y onsistent",
        decay = 0.66
)
public final class PacketVerticalDrift extends Check implements PostPredictionCheck {
    private double yMap;
    private double yDifference;

    public PacketVerticalDrift(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (isFlying(event.getPacketType())) {
            // Exempt states (interaction, flying) must skip the check, so the exemption test is negated;
            // an un-negated test would run the check only for exempt players.
            if (player.getLocationData() == null
                    || player.getLastLocationData() == null
                    || !player.onGround
                    || isExempt(ExemptType.INTERACT, ExemptType.FLYING)) return;
            final double dif = yMap - player.getLocationData().getY();
            final int d = (int) (dif * 100);
            if ((dif > 0 && dif < 0.2) && (d != 98 && d != 99 && d != 97)) {
                if (Math.abs(dif - yDifference) == (Math.round(Math.abs(dif - yDifference) * 100.0) / 100.0)) {
                    if (buffer++ > 2) {
                        if (reportViolation("dif= " + dif + "\nbuffer= " + buffer)) {
                            player.mitigateDamage();
                        }
                    }
                } else {
                    decayBufferOrViolations();
                }
            }
            yDifference = dif;
            yMap = player.getLocationData().getY();
        }
    }
}
