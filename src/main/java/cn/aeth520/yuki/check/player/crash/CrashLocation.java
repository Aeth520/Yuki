package cn.aeth520.yuki.check.player.crash;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

/**
 * Invalid Location.
 */
@CheckData(
        name = "CrashLocation",
        type = CheckType.CRASH,
        configName = "CrashLocation",
        description = "Invalid Location"
)
public final class CrashLocation extends Check implements PacketCheck {
    final double value = 2.9999999E7D;

    public CrashLocation(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            WrapperPlayClientPlayerFlying packet = new WrapperPlayClientPlayerFlying(event);

            if (isExempt(ExemptType.TELEPORT)) return;

            if (packet.hasPositionChanged()) {
                if (Math.abs(packet.getLocation().getX()) > value
                        || Math.abs(packet.getLocation().getZ()) > value
                        || Math.abs(packet.getLocation().getY()) > Integer.MAX_VALUE) {
                    if (reportViolation()) {
                        kickPlayer();
                        event.setCancelled(true);
                        player.getSetbackTeleportUtil().executeViolationSetback();
                        player.onPacketCancel();
                    }
                }
            }
        }
    }
}
