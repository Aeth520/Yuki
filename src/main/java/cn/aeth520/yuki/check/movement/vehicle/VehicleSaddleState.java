package cn.aeth520.yuki.check.movement.vehicle;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.player.PlayerSession;

/**
 * Vehicle movement while the client reports no saddled mount.
 */
@CheckData(
        name = "VehicleSaddleState",
        type = CheckType.ENTITY,
        description = "Vehicle movement while the client reports no saddled mount"
)
public final class VehicleSaddleState extends Check implements PostPredictionCheck {
    public VehicleSaddleState(PlayerSession player) {
        super(player);
    }

    public void rewardPlayer() {
        decayViolations();
    }
}
