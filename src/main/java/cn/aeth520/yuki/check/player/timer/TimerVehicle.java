package cn.aeth520.yuki.check.player.timer;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;

@CheckData(
        name = "TimerVehicle",
        type = CheckType.TIMER,
        configName = "TimerVehicle",
        description = "Invalid Game Speed In Vehicle",
        setback = 10
)
public final class TimerVehicle extends TimerBalance {
    boolean isDummy = false;

    public TimerVehicle(PlayerSession player) {
        super(player);
    }

    @Override
    public boolean shouldCountPacketForTimer(PacketTypeCommon packetType) {
        if (isExempt(ExemptType.JOIN, ExemptType.NOT_COMBAT, ExemptType.TELEPORT, ExemptType.VEHICLE_DIED, ExemptType.LAGGING, ExemptType.FLYING))
            return false;

        if (packetType == PacketType.Play.Client.VEHICLE_MOVE) {
            isDummy = false;
            return true;
        }

        if (packetType == PacketType.Play.Client.STEER_VEHICLE) {
            if (isDummy) {
                return true;
            }

            isDummy = true;

        }
        return false;
    }
}
