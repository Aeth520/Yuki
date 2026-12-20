package cn.aeth520.yuki.check.player.impossible;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

/**
 * Checks for small GCD in y coordinates.
 */
@CheckData(
        name = "ImpossibleGcd",
        type = CheckType.IMPOSSIBLE,
        configName = "ImpossibleGcd",
        description = "Checks for small GCD in y coordinates.",
        experimental = true
)
public final class ImpossibleGcd extends Check implements PacketCheck {
    public ImpossibleGcd(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            if (isExempt(ExemptType.TELEPORT, ExemptType.RESPAWN, ExemptType.SERVER_VERSION)) {
                return;
            }

            final double gcd = MathUtil.gcd_eac(player.y, player.lastY);

            if (String.valueOf(gcd).contains("E")) {
                if (reportViolation("gcd= " + gcd)) {
                    event.setCancelled(true);
                    player.onPacketCancel();
                    player.getSetbackTeleportUtil().executeViolationSetback();
                }
            }
        }
    }
}
