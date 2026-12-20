package cn.aeth520.yuki.check.player.crash;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.world.Location;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

/**
 * Packet carrying NaN or infinite coordinates.
 */
@CheckData(
        name = "CrashNaN",
        type = CheckType.CRASH,
        configName = "CrashNaN",
        description = "Packet carrying NaN or infinite coordinates",
        setback = 1
)
public final class CrashNaN extends Check implements PacketCheck {
    public CrashNaN(PlayerSession playerSession) {
        super(playerSession);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            final WrapperPlayClientPlayerFlying flying = new WrapperPlayClientPlayerFlying(event);

            if (flying.hasPositionChanged()) {
                Location pos = flying.getLocation();
                if (Double.isNaN(pos.getX())
                        || Double.isNaN(pos.getY())
                        || Double.isNaN(pos.getZ())
                        || Double.isInfinite(pos.getX())
                        || Double.isInfinite(pos.getY())
                        || Double.isInfinite(pos.getZ())
                        || Float.isNaN(pos.getYaw())
                        || Float.isNaN(pos.getPitch())
                        || Float.isInfinite(pos.getYaw())
                        || Float.isInfinite(pos.getPitch())) {
                    if (reportViolation("x= " + pos.getX()
                            + "\ny= " + pos.getY()
                            + "\nz= " + pos.getZ()
                            + "\nyaw= " + pos.getYaw()
                            + "\npitch= " + pos.getPitch()) && shouldModifyPackets()) {
                        player.getSetbackTeleportUtil().executeViolationSetback();
                        player.onPacketCancel();
                        event.setCancelled(true);
                        kickPlayer();
                    }
                }
            }
        }
    }
}
