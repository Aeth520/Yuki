package cn.aeth520.yuki.check.util.handler;

import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.VehicleCheck;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.update.PositionUpdate;
import cn.aeth520.yuki.util.update.VehiclePositionUpdate;

/**
 * Runs the vehicle prediction pipeline for incoming packets.
 */
@CheckData(
        utilityClass = true,
        description = "Runs the vehicle prediction pipeline for incoming packets"
)
public final class VehiclePredictionHandler extends Check implements VehicleCheck {
    public VehiclePredictionHandler(PlayerData playerData) {
        super(playerData);
    }

    @Override
    public void process(VehiclePositionUpdate vehicleUpdate) {

        player.movementCheckRunner.processAndCheckMovementPacket(new PositionUpdate(vehicleUpdate.getFrom(), vehicleUpdate.getTo(), false, null, null, vehicleUpdate.isTeleport()));
    }
}
