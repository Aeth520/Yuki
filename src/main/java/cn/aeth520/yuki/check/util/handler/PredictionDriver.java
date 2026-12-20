package cn.aeth520.yuki.check.util.handler;

import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PositionCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PositionUpdate;

/**
 * Runs the movement prediction pipeline for incoming packets.
 */
@CheckData(
        utilityClass = true,
        description = "Runs the movement prediction pipeline for incoming packets"
)
public final class PredictionDriver extends Check implements PositionCheck {
    public PredictionDriver(PlayerSession playerSession) {
        super(playerSession);
    }

    @Override
    public void onPositionUpdate(PositionUpdate positionUpdate) {
        if (!player.inVehicle()) {
            player.motionRunner.processAndCheckMovementPacket(positionUpdate);
        }
    }
}
